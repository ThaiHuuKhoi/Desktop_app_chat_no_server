package com.datn.chatp2p.p2p.signaling;

import com.datn.chatp2p.common.signal.SignalMessage;
import com.datn.chatp2p.common.signal.SignalType;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Cai dat that cua {@link SignalingClient} bang {@code java.net.http.HttpClient}
 * (co san trong JDK, khong can them thu vien) - Tai-lieu-ky-thuat.md Phan E.6.4.
 *
 * <p>Chi lo dung 1 viec: (de)serialize {@link SignalMessage} sang/tu JSON va
 * chuyen qua lai qua WebSocket toi endpoint {@code /ws} cua {@code signaling-server}.
 * Khong biet gi ve noi dung ben trong {@code payload} (SDP/ICE credentials) - do
 * la viec cua lop goi no (vi du bo dieu phoi ICE se tu serialize/deserialize
 * {@code IceOfferPayload}/{@code IceAnswerPayload} roi dua chuoi JSON do vao
 * {@link #sendOffer}/{@link #sendAnswer} nhu mot {@code payload} co hoi).
 *
 * <p><b>Tu dong reconnect</b> (Tai-lieu-ky-thuat.md Phan H.3): neu WebSocket dong
 * BAT THUONG (mat mang, server sap) SAU KHI da ket noi thanh cong it nhat 1 lan,
 * tu dong thu ket noi lai voi backoff tang dan (1s, 2s, 4s... toi da 30s), roi tu
 * gui lai JOIN de tham gia lai dung phong - KHONG can lop goi (RoomSession) tu xu
 * ly. Chi goi {@link #connect} lan DAU (khi con chua ket noi lan nao) moi nem loi
 * ngay neu that bai - dung hanh vi cu, khong thay doi hop dong hien co. Dang ky
 * {@link #onConnectionStateChanged} de biet luc nao dang "Mat ket noi, dang thu
 * lai..." (vi du hien len UI) - day la method rieng cua lop nay, KHONG thuoc
 * {@link SignalingClient}, vi khong phai moi cai dat (vd fake dung cho test) can
 * co khai niem reconnect.
 */
public final class WebSocketSignalingClient implements SignalingClient {
    private static final Logger LOG = Logger.getLogger(WebSocketSignalingClient.class.getName());

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration INITIAL_RECONNECT_DELAY = Duration.ofSeconds(1);
    /**
     * Cho toi da giua 2 lan thu ket noi lai (1, 2, 4, 8, 10, 10... s). Truoc day 30 s: mat mang lau thi co mang lai
     * van co the phai cho toi 30 s moi vao lai phong (va moi gui lai duoc tin chua toi noi). 10 s van du thua de
     * khong don server khi server khoi dong lai (moi client chi 1 lan thu / 10 s).
     */
    private static final Duration MAX_RECONNECT_DELAY = Duration.ofSeconds(10);
    /**
     * Client tu hoi tham server: gui WebSocket Ping moi khoang nay. Server cung Ping client moi 15 s
     * ({@code SignalingWebSocketHandler.HEARTBEAT_INTERVAL_MILLIS}), nen binh thuong client nghe thay server it
     * nhat 2 lan / 15 s.
     */
    static final Duration PING_INTERVAL = Duration.ofSeconds(15);
    /**
     * Khong nghe thay gi tu server (Pong, Ping, ban tin) trong khoang nay thi coi ket noi da chet - vd may ngu
     * roi thuc day, router treo: TCP chet lang le, {@code onClose}/{@code onError} khong bao gio duoc goi. Bang
     * nguong cua server (35 s), hon 2 lan hoi tham de 1 goi roi tren duong khong lam ngat oan.
     */
    static final Duration SILENCE_TIMEOUT = Duration.ofSeconds(35);

    private final Duration pingInterval;
    private final Duration silenceTimeout;

    public WebSocketSignalingClient() {
        this(PING_INTERVAL, SILENCE_TIMEOUT);
    }

    /** Cho test rut ngan thoi gian hoi tham. */
    WebSocketSignalingClient(Duration pingInterval, Duration silenceTimeout) {
        this.pingInterval = pingInterval;
        this.silenceTimeout = silenceTimeout;
    }

    /** Trang thai ket noi toi signaling server - dung cho {@link #onConnectionStateChanged}. */
    public enum ConnectionState {
        CONNECTED,
        /** Vua mat ket noi bat thuong, dang tu dong thu lai voi backoff. */
        RECONNECTING,
        /** Nguoi dung/lop goi chu dong {@link #disconnect()} - se KHONG tu ket noi lai. */
        DISCONNECTED
    }

    /**
     * Bo qua truong la: server moi hon co the gui them truong (vd {@code authenticated}) - client khong
     * duoc vi the ma loi parse, mat ca ban tin PEER_LIST / PEER_JOINED.
     */
    private final ObjectMapper objectMapper = new ObjectMapper()
            .configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private final SignalMessageDispatcher dispatcher = new SignalMessageDispatcher();
    private final StringBuilder incomingTextBuffer = new StringBuilder();
    private final ScheduledExecutorService reconnectExecutor = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "signaling-client-reconnect");
        thread.setDaemon(true);
        return thread;
    });

    /**
     * "Ma noi lai" ngau nhien 256 bit, sinh 1 lan cho doi tuong nay (moi lan vao phong la 1 doi tuong moi) va
     * gui kem MOI JOIN, ke ca JOIN lai sau khi tu ket noi lai. Rot mang vai giay, server chua kip phat hien
     * ket noi cu da chet: nho ma nay server nhan ra dung minh va thay ket noi cu, thay vi tu choi
     * DUPLICATE_PEER va day minh ve sanh. Xem {@code SignalMessage#getRejoinKey}.
     */
    private final String rejoinKey = newRejoinKey();

    private volatile WebSocket webSocket;
    /** Listener cua {@link #webSocket} hien tai - giu thoi diem lan cuoi nghe thay server. */
    private volatile SignalingWebSocketListener currentListener;
    private volatile boolean heartbeatStarted;
    private volatile long lastPingSentMillis;
    private volatile String serverUri;
    private volatile String roomId;
    private volatile String peerId;
    private volatile String userName;
    private volatile String authToken;
    private volatile boolean intentionallyDisconnected;
    private volatile Duration nextReconnectDelay = INITIAL_RECONNECT_DELAY;
    private volatile Consumer<ConnectionState> connectionStateHandler;

    @Override
    public void connect(String serverUri, String roomId, String peerId, String userName) {
        this.serverUri = serverUri;
        this.roomId = roomId;
        this.peerId = peerId;
        this.userName = userName;
        this.intentionallyDisconnected = false;
        this.nextReconnectDelay = INITIAL_RECONNECT_DELAY;

        // Lan dau: de loi nem thang ra ngoai nhu cu (khong tu retry) - chi
        // KHI DA KET NOI DUOC IT NHAT 1 LAN, mat ket noi sau do moi tu dong
        // reconnect (xem handleUnexpectedDisconnect).
        establishConnection();
        startHeartbeat();
    }

    /**
     * Lich hoi tham server, chay suot vong doi client (ke ca luc dang ket noi lai), dung khi {@link #disconnect()}.
     * Chay tren {@link #reconnectExecutor} nen khong chay xen voi 1 lan thu ket noi lai.
     */
    private void startHeartbeat() {
        if (heartbeatStarted) {
            return;
        }
        heartbeatStarted = true;
        long tickMillis = Math.max(50, Math.min(pingInterval.toMillis(), silenceTimeout.toMillis()) / 3);
        try {
            reconnectExecutor.scheduleWithFixedDelay(this::checkHeartbeatSafely,
                    tickMillis, tickMillis, TimeUnit.MILLISECONDS);
        } catch (java.util.concurrent.RejectedExecutionException e) {
            // disconnect() da chay
        }
    }

    private void checkHeartbeatSafely() {
        try {
            checkHeartbeat(System.currentTimeMillis());
        } catch (RuntimeException e) {
            // 1 task cua scheduleWithFixedDelay nem loi se bi huy vinh vien - khong de dieu do xay ra.
            LOG.fine(() -> "Kiem tra heartbeat signaling loi: " + e.getMessage());
        }
    }

    /**
     * Im lang qua {@link #silenceTimeout} thi coi ket noi da chet: bo listener cu (de su kien tre cua socket cu
     * khong kich hoat them 1 lan ket noi lai), cat socket cu, va vao vong ket noi lai nhu khi mat ket noi binh
     * thuong. Con song thi gui Ping moi {@link #pingInterval}.
     *
     * <p>Dung dong ho thuc ({@code currentTimeMillis}) vi no van chay trong luc may ngu: vua thuc day, lan kiem
     * tra dau tien thay da im lang may phut va ket noi lai ngay.
     */
    private void checkHeartbeat(long nowMillis) {
        if (intentionallyDisconnected) {
            return;
        }
        SignalingWebSocketListener listener = currentListener;
        if (listener == null || listener.isAbandoned()) {
            return; // dang ket noi lai
        }
        long silentMillis = nowMillis - listener.lastSeenMillis;
        if (silentMillis > silenceTimeout.toMillis()) {
            LOG.warning(() -> "Signaling: khong nghe thay server trong " + silentMillis
                    + " ms (may vua ngu day, hoac mang chet lang le) - dong ket noi cu va ket noi lai");
            if (listener.abandon()) {
                WebSocket dead = listener.socket;
                if (dead != null) {
                    dead.abort();
                }
                handleUnexpectedDisconnect();
            }
            return;
        }
        if (nowMillis - lastPingSentMillis >= pingInterval.toMillis()) {
            WebSocket socket = listener.socket;
            if (socket != null) {
                lastPingSentMillis = nowMillis;
                socket.sendPing(java.nio.ByteBuffer.allocate(0));
            }
        }
    }

    public void setAuthToken(String authToken) {
        this.authToken = authToken;
    }

    /** Dang ky nhan thong bao khi trang thai ket noi doi (vd de hien UI "Mat ket noi, dang thu lai..."). */
    public void onConnectionStateChanged(Consumer<ConnectionState> handler) {
        this.connectionStateHandler = handler;
    }

    @Override
    public void onPeerJoined(Consumer<SignalMessage> handler) {
        dispatcher.register(SignalType.PEER_JOINED, handler);
    }

    @Override
    public void onPeerLeft(Consumer<SignalMessage> handler) {
        dispatcher.register(SignalType.PEER_LEFT, handler);
    }

    @Override
    public void onPeerList(Consumer<SignalMessage> handler) {
        dispatcher.register(SignalType.PEER_LIST, handler);
    }

    @Override
    public void onOffer(Consumer<SignalMessage> handler) {
        dispatcher.register(SignalType.OFFER, handler);
    }

    @Override
    public void onAnswer(Consumer<SignalMessage> handler) {
        dispatcher.register(SignalType.ANSWER, handler);
    }

    @Override
    public void onIceCandidate(Consumer<SignalMessage> handler) {
        dispatcher.register(SignalType.ICE_CANDIDATE, handler);
    }

    @Override
    public void onJoinRejected(Consumer<SignalMessage> handler) {
        dispatcher.register(SignalType.JOIN_REJECTED, handler);
    }

    @Override
    public void sendOffer(String toPeerId, String sdp) {
        sendTargeted(SignalType.OFFER, toPeerId, sdp);
    }

    @Override
    public void sendAnswer(String toPeerId, String sdp) {
        sendTargeted(SignalType.ANSWER, toPeerId, sdp);
    }

    @Override
    public void sendIceCandidate(String toPeerId, String candidate) {
        sendTargeted(SignalType.ICE_CANDIDATE, toPeerId, candidate);
    }

    @Override
    public void disconnect() {
        intentionallyDisconnected = true;
        reconnectExecutor.shutdownNow(); // huy moi lan thu reconnect dang cho lich

        WebSocket socket = this.webSocket;
        if (socket == null) {
            notifyState(ConnectionState.DISCONNECTED);
            return;
        }
        SignalMessage leave = new SignalMessage();
        leave.setType(SignalType.LEAVE);
        leave.setRoomId(roomId);
        leave.setFromPeerId(peerId);
        sendMessage(leave);

        socket.sendClose(WebSocket.NORMAL_CLOSURE, "leave")
                .exceptionally(e -> null)
                .join();
        notifyState(ConnectionState.DISCONNECTED);
    }

    /** Mo ket noi that (dung chung boi lan connect() dau va moi lan thu reconnect). */
    private void establishConnection() {
        URI wsUri = URI.create(serverUri + "/ws");
        LOG.info(() -> "Signaling connecting: " + wsUri + ", peerId=" + peerId);
        SignalingWebSocketListener listener = new SignalingWebSocketListener();
        CompletableFuture<WebSocket> connecting = HttpClient.newHttpClient()
                .newWebSocketBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .buildAsync(wsUri, listener);

        WebSocket socket;
        try {
            socket = connecting.get(CONNECT_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            throw new IllegalStateException("Qua thoi gian cho ket noi toi signaling server: " + wsUri, e);
        } catch (Exception e) {
            throw new IllegalStateException("Khong the ket noi toi signaling server: " + wsUri, e);
        }

        listener.socket = socket;
        listener.markSeen();
        this.webSocket = socket;
        this.currentListener = listener;
        LOG.info(() -> "Signaling connected: " + wsUri + ", peerId=" + peerId);
        this.nextReconnectDelay = INITIAL_RECONNECT_DELAY; // reset backoff sau khi ket noi lai thanh cong
        notifyState(ConnectionState.CONNECTED);
        sendMessage(buildJoin());
    }

    /** Ban tin JOIN gui moi lan ket noi (lan dau va moi lan ket noi lai) - package-private cho test. */
    SignalMessage buildJoin() {
        SignalMessage join = SignalMessage.join(roomId, peerId, userName);
        join.setAuthToken(authToken);
        join.setRejoinKey(rejoinKey);
        return join;
    }

    private static String newRejoinKey() {
        byte[] bytes = new byte[32];
        new java.security.SecureRandom().nextBytes(bytes);
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Goi tu Listener khi WebSocket dong/loi BAT THUONG (khong phai do chinh minh goi disconnect()). */
    private void handleUnexpectedDisconnect() {
        if (intentionallyDisconnected) {
            return;
        }
        notifyState(ConnectionState.RECONNECTING);
        scheduleReconnectAttempt();
    }

    private void scheduleReconnectAttempt() {
        Duration delay = nextReconnectDelay;
        try {
            reconnectExecutor.schedule(this::attemptReconnect, delay.toMillis(), TimeUnit.MILLISECONDS);
        } catch (java.util.concurrent.RejectedExecutionException e) {
            // reconnectExecutor da bi shutdown (disconnect() vua duoc goi giua chung) - bo qua, dung retry.
            return;
        }
        Duration doubled = delay.multipliedBy(2);
        nextReconnectDelay = doubled.compareTo(MAX_RECONNECT_DELAY) > 0 ? MAX_RECONNECT_DELAY : doubled;
    }

    private void attemptReconnect() {
        if (intentionallyDisconnected) {
            return;
        }
        try {
            establishConnection();
        } catch (RuntimeException e) {
            // Van chua ket noi lai duoc (server con sap, mang con mat...) - thu tiep voi backoff da tang.
            scheduleReconnectAttempt();
        }
    }

    private void notifyState(ConnectionState state) {
        Consumer<ConnectionState> handler = connectionStateHandler;
        if (handler != null) {
            handler.accept(state);
        }
    }

    private void sendTargeted(SignalType type, String toPeerId, String payload) {
        SignalMessage message = new SignalMessage();
        message.setType(type);
        message.setRoomId(roomId);
        message.setFromPeerId(peerId);
        message.setToPeerId(toPeerId);
        message.setPayload(payload);
        sendMessage(message);
    }

    private void sendMessage(SignalMessage message) {
        WebSocket socket = this.webSocket;
        if (socket == null) {
            throw new IllegalStateException("Chua ket noi toi signaling server - goi connect() truoc");
        }
        try {
            if (message.getType() != SignalType.JOIN) {
                message.setAuthToken(authToken);
            }
            String json = objectMapper.writeValueAsString(message);
            LOG.info(() -> "Signaling send: type=" + message.getType()
                    + ", from=" + message.getFromPeerId()
                    + ", to=" + message.getToPeerId()
                    + ", payloadLength=" + (message.getPayload() == null ? 0 : message.getPayload().length()));
            socket.sendText(json, true);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Khong serialize duoc SignalMessage: " + message, e);
        }
    }

    /**
     * WebSocket co the chia 1 ban tin thanh nhieu frame (tham so {@code last}
     * bao khi nao ket thuc) - phai gop lai truoc khi parse JSON, khong duoc
     * gia dinh moi lan goi {@code onText} la 1 ban tin day du.
     */
    private final class SignalingWebSocketListener implements WebSocket.Listener {

        /** Lan cuoi nghe thay server tren socket nay (ban tin, Ping hay Pong) - xem {@link #checkHeartbeat}. */
        volatile long lastSeenMillis = System.currentTimeMillis();
        volatile WebSocket socket;
        /** Da xu ly "socket nay chet" (1 lan duy nhat): onClose, onError hay heartbeat, cai nao toi truoc. */
        private final java.util.concurrent.atomic.AtomicBoolean abandoned = new java.util.concurrent.atomic.AtomicBoolean();

        void markSeen() {
            lastSeenMillis = System.currentTimeMillis();
        }

        boolean isAbandoned() {
            return abandoned.get();
        }

        boolean abandon() {
            return abandoned.compareAndSet(false, true);
        }

        @Override
        public void onOpen(WebSocket webSocket) {
            socket = webSocket;
            markSeen();
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onPing(WebSocket webSocket, java.nio.ByteBuffer message) {
            // Server Ping moi 15 s; JDK tu tra Pong. PHAI request(1) nhu cai dat mac dinh, neu khong se ngung nhan.
            markSeen();
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onPong(WebSocket webSocket, java.nio.ByteBuffer message) {
            markSeen(); // tra loi Ping do chinh client gui
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            markSeen();
            incomingTextBuffer.append(data);
            webSocket.request(1);

            if (last) {
                String json = incomingTextBuffer.toString();
                incomingTextBuffer.setLength(0);
                try {
                    SignalMessage message = objectMapper.readValue(json, SignalMessage.class);
                    LOG.info(() -> "Signaling receive: type=" + message.getType()
                            + ", from=" + message.getFromPeerId()
                            + ", to=" + message.getToPeerId()
                            + ", payloadLength=" + (message.getPayload() == null ? 0 : message.getPayload().length()));
                    dispatcher.dispatch(message);
                } catch (IOException e) {
                    // Ban tin loi dinh dang - bo qua, khong lam sap ca ket noi
                    // (dung nguyen tac xu ly loi o Tai-lieu-ky-thuat.md Phan H.1).
                }
            }
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            // Server/mang dong ket noi (khong phai minh chu dong goi disconnect(),
            // truong hop do da duoc danh dau intentionallyDisconnected=true truoc
            // khi goi sendClose - xem handleUnexpectedDisconnect kiem tra co flag nay).
            // abandon(): heartbeat co the da xu ly socket nay roi - khong ket noi lai them lan nua.
            if (abandon()) {
                handleUnexpectedDisconnect();
            }
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            if (abandon()) {
                handleUnexpectedDisconnect();
            }
        }
    }
}
