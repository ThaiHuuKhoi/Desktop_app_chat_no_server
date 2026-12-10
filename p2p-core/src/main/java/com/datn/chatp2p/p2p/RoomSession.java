package com.datn.chatp2p.p2p;

import com.datn.chatp2p.common.channel.DataChannel;
import com.datn.chatp2p.common.protocol.Envelope;
import com.datn.chatp2p.common.protocol.EnvelopeType;
import com.datn.chatp2p.common.signal.SignalMessage;
import com.datn.chatp2p.common.signal.ice.IceAnswerPayload;
import com.datn.chatp2p.common.signal.ice.IceOfferPayload;
import com.datn.chatp2p.crypto.KeyExchangeService;
import com.datn.chatp2p.p2p.ice.IceP2pConnectionEstablisher;
import com.datn.chatp2p.p2p.ice.TurnServerConfig;
import com.datn.chatp2p.p2p.signaling.SignalingClient;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.ice4j.TransportAddress;

import java.io.IOException;
import java.security.KeyPair;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Quan ly TAT CA peer trong 1 phong - "PeerRoom" cua chitchatter phia Java
 * (Tai-lieu-ky-thuat.md Phan E.4). La lop DUY NHAT trong p2p-core biet ca 3
 * mang da co: {@link SignalingClient} (tim nhau), {@link IceP2pConnectionEstablisher}
 * (thiet lap ket noi), {@link PeerConnection} (trao khoa + Envelope) - cac lop
 * kia khong biet ve nhau, chi RoomSession noi chung lai.
 *
 * <p><b>Ai chu dong, ai tra loi</b> (quy uoc bat buoc de 2 ben khong cung luc
 * gui OFFER hoac cung cho nhau - se ket noi khong bao gio xong):
 * <ul>
 *   <li>Peer thay trong {@code PEER_LIST} luc vua vao phong (nghia la ho da
 *       vao TRUOC minh) -> <b>minh chu dong gui OFFER</b> ({@link #connectAsOfferer}).</li>
 *   <li>Peer bao qua {@code PEER_JOINED} (vao SAU minh) -> ho se thay minh
 *       trong PEER_LIST cua HO va tu gui OFFER cho minh -> minh chi can
 *       cho va {@link #handleOffer} khi OFFER toi, KHONG tu goi offer.</li>
 * </ul>
 *
 * <p><b>Chua lam</b> (xem docs/Bao-cao-thuc-hien-Nhiem-vu-A.md muc "Chua lam"):
 * gui/xac thuc tu dong {@code EnvelopeType.PEER_IDENTITY} ngay sau khi
 * {@code PeerConnection} handshake xong (can {@code IdentitySignatureService}
 * o module crypto, chua co) - {@code verificationState} hien luon giu nguyen
 * gia tri mac dinh {@code UNVERIFIED} cua {@link PeerConnection}.
 */
public final class RoomSession {
    private static final Logger LOG = Logger.getLogger(RoomSession.class.getName());

    private final String roomId;
    private final String selfPeerId;
    private final String selfUserName;
    private final SignalingClient signalingClient;
    private final List<TransportAddress> stunServers;
    /**
     * TURN dung cho moi ICE agent tao tu nay ve. Neu nguoi goi truyen cau hinh co dinh (test) thi giu nguyen;
     * neu khong, lay tai khoan tam thoi server gui kem PEER_LIST / PEER_JOINED (xem {@link #adoptTurn}).
     */
    private volatile List<TurnServerConfig> turnServers;
    private final boolean fixedTurn;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final Map<String, PeerConnection> peers = new ConcurrentHashMap<>();
    private final Map<String, IceP2pConnectionEstablisher> pendingEstablishers = new ConcurrentHashMap<>();
    /**
     * {@link IceP2pConnectionEstablisher} (va {@code Agent} ice4j ben trong no)
     * cua TUNG peer DA ket noi xong (khac {@link #pendingEstablishers}, chi
     * chua cac phien CON DANG CHAY). Truoc day {@code onIceConnected} chi xoa
     * establisher khoi {@code pendingEstablishers} ma KHONG giu lai o dau ca -
     * tham chieu CUOI CUNG toi no bi mat, khong con cach nao goi dispose()
     * (agent.free()) sau nay nua du peer da roi phong that su qua leave()/
     * PEER_LEFT. {@code P2pDataChannel.close()} (goi qua {@code PeerConnection.close()})
     * chi dong 1 THAM CHIEU {@code DatagramSocket} lay tu {@code component.getSocket()} -
     * KHONG du de giai phong that su cong UDP o muc OS (da xac nhan that: van
     * con {@code BindException} khi thu bind lai dung cong do SAU KHI da
     * close() PeerConnection nhung CHUA dispose() Agent ben duoi) - phai goi
     * dung {@code establisher.dispose()} (agent.free()) moi giai phong duoc,
     * dung nguyen tac da biet tu {@link RoomSessionDuplicateOfferSecurityTest}
     * (o do la truong hop establisher CHUA hoan tat; day la truong hop establisher
     * DA hoan tat - cung 1 nguyen nhan goc, khac giai doan vong doi).
     */
    private final Map<String, IceP2pConnectionEstablisher> connectedEstablishers = new ConcurrentHashMap<>();
    /** userName cua peer bao qua PEER_JOINED, giu tam de gan vao PeerConnection khi ICE xong (chi dung khi minh la ben tra loi). */
    private final Map<String, String> pendingUserNames = new ConcurrentHashMap<>();
    /**
     * Thong tin tai khoan server bao qua PEER_LIST / PEER_JOINED (tai khoan hay khach, khoa da dang ky),
     * gan vao PeerConnection khi ICE xong. Chi lay tu 2 ban tin do server tu tao, khong tu OFFER do
     * peer khac gui (server da xoa cac truong nay khi chuyen tiep).
     */
    private final Map<String, SignalMessage.PeerInfo> announcedPeers = new ConcurrentHashMap<>();
    /**
     * Peer da bi tang tren chu dong ngat ({@link #disconnectPeer}) - vd khong co bang chung mat khau phong,
     * hoac chu ky danh tinh sai. Giu trong SUOT phien (khong xoa khi PEER_LEFT): neu khong, peer do chi can
     * gui lai OFFER (hoac signaling bi chiem gui OFFER mang peerId cua ho) la mo duoc duong moi. Kich thuoc
     * bi chan boi so nguoi tung bi ngat trong 1 phien, rat nho.
     */
    private final java.util.Set<String> blockedPeers = ConcurrentHashMap.newKeySet();

    private final Map<EnvelopeType, List<BiConsumer<String, Envelope>>> envelopeHandlers =
            new EnumMap<>(EnvelopeType.class);
    /**
     * True ngay khi {@link #leave()} bat dau chay - dung de {@link #onIceConnected}
     * (chay tren thread rieng cua ice4j, khong dong bo voi leave()) co the tu
     * nhan biet va BO QUA neu no toi TRE hon leave() da chay xong, thay vi
     * "hoi sinh" 1 PeerConnection ma khong ai con don dep - xem
     * RoomSessionLateIceCallbackAfterLeaveTest (da xac nhan bang test that:
     * truoc khi co co nay, callback tre van them duoc PeerConnection moi vao
     * peers du leave() da chay va clear() xong).
     *
     * <p>Luu y day la giam thieu THEO KIEU BEST-EFFORT, khong phai khoa dong
     * bo tuyet doi: van con 1 khe ho ly thuyet cuc hep (onIceConnected doc co
     * nay la false, ngay sau do leave() moi set true va clear() - TOCTOU kinh
     * dien) - nhung khe ho nay chi xay ra neu callback ICE va leave() chay
     * GAN NHU DUNG LUC nhau toi tung nano-giay, trong khi truong hop THUC TE
     * hay gap (callback ICE tre hon leave() rat nhieu, do do tre mang that)
     * da duoc chan hoan toan. Chap nhan duoc theo cung tinh than voi fix chan
     * gia mao nguon goi tin o P2pDataChannel (cung la giam thieu mot phan,
     * khong phai tuyet doi).
     */
    private volatile boolean left;
    private volatile Consumer<PeerConnection> onPeerJoinedHandler;
    private volatile Consumer<String> onPeerLeftHandler;
    private volatile BiConsumer<String, Throwable> onConnectionFailedHandler;
    private volatile Consumer<String> onJoinRejectedHandler;

    /**
     * @param roomId        ten phong (hoac {@code effectiveRoomId} da bam neu phong rieng tu -
     *                      xem Tai-lieu-ky-thuat.md Phan E.12.3, chua cai dat trong lop nay).
     * @param selfPeerId    id on dinh cua chinh minh trong phong nay.
     * @param selfUserName  ten hien thi cua chinh minh.
     * @param signalingClient thuong la {@code WebSocketSignalingClient} that; co the la fake khi test.
     * @param stunServers   danh sach STUN server truyen cho MOI {@link IceP2pConnectionEstablisher}
     *                      moi tao - xem {@code IceP2pConnectionEstablisher} de biet vi sao can.
     */
    public RoomSession(
            String roomId,
            String selfPeerId,
            String selfUserName,
            SignalingClient signalingClient,
            List<TransportAddress> stunServers) {
        this(roomId, selfPeerId, selfUserName, signalingClient, stunServers, List.of());
    }

    /**
     * @param stunServers danh sach STUN server - xem constructor kia.
     * @param turnServers danh sach TURN server DU PHONG truyen cho MOI
     *                    {@link IceP2pConnectionEstablisher} moi tao (co the
     *                    rong) - xem {@code IceP2pConnectionEstablisher} de
     *                    biet khi nao thuc su can (STUN khong du, ca 2 peer
     *                    cung sau NAT doi xung).
     */
    public RoomSession(
            String roomId,
            String selfPeerId,
            String selfUserName,
            SignalingClient signalingClient,
            List<TransportAddress> stunServers,
            List<TurnServerConfig> turnServers) {
        this.roomId = roomId;
        this.selfPeerId = selfPeerId;
        this.selfUserName = selfUserName;
        this.signalingClient = signalingClient;
        this.stunServers = stunServers;
        this.turnServers = turnServers;
        this.fixedTurn = !turnServers.isEmpty();

        signalingClient.onPeerList(this::handlePeerList);
        signalingClient.onPeerJoined(this::handlePeerJoinedNotice);
        signalingClient.onPeerLeft(this::handlePeerLeftNotice);
        signalingClient.onOffer(this::handleOffer);
        signalingClient.onAnswer(this::handleAnswer);
        signalingClient.onJoinRejected(message -> {
            Consumer<String> handler = onJoinRejectedHandler;
            if (handler != null && !left) {
                handler.accept(message.getPayload());
            }
        });
    }

    /**
     * Goi khi signaling server tu choi JOIN (sai mat khau, phong day, token het han...), kem ma ly do
     * {@link com.datn.chatp2p.common.signal.JoinRejectReason}. Nguoi goi nen {@link #leave()}.
     */
    public void onJoinRejected(Consumer<String> handler) {
        this.onJoinRejectedHandler = handler;
    }

    /** Ket noi toi signaling server va gui JOIN - bat dau toan bo vong doi cua phong. */
    public void join(String signalingServerUri) {
        LOG.info(() -> "Signaling join: server=" + signalingServerUri
                + ", room=" + roomId + ", selfPeerId=" + selfPeerId);
        signalingClient.connect(signalingServerUri, roomId, selfPeerId, selfUserName);
    }

    /** Dong toan bo ket noi voi moi peer, huy cac phien ICE dang cho, roi ngat signaling. */
    public void leave() {
        left = true;
        // QUAN TRONG (chiu loi, dung nguyen tac H.1 da ap dung o moi noi khac
        // trong lop nay - vd broadcast(), dispatchEnvelope()): 2 vong lap ben
        // duoi TRUOC DAY khong boc try/catch cho tung phan tu - neu 1
        // connection.close()/establisher.dispose() nem loi (vd Agent.free() cua
        // ice4j gap trang thai bat thuong, hoac 1 DataChannel that tuong lai co
        // the nem loi khi dong - cac cai dat hien tai (P2pDataChannel,
        // LoopbackDataChannel) khong nem, nhung khong nen gia dinh MOI cai dat
        // DataChannel trong tuong lai deu the), vong lap se dung NGAY LAP TUC -
        // TAT CA cac peer/establisher CON LAI se khong bao gio duoc dong/giai
        // phong, VA signalingClient.disconnect() cuoi cung cung khong bao gio
        // duoc goi - ro ri toan bo phan con lai cua phong ngay tai chinh thoi
        // diem nguoi dung chu dong roi phong (leave()).
        for (PeerConnection connection : peers.values()) {
            try {
                connection.close();
            } catch (RuntimeException e) {
                // Bo qua, tiep tuc dong cac peer con lai - 1 peer loi khi dong
                // khong duoc chan viec don dep cac peer khac.
            }
        }
        peers.clear();
        // QUAN TRONG: PHAI dispose() establisher cua TUNG peer DA ket noi xong
        // (xem javadoc cua connectedEstablishers) - connection.close() o vong lap
        // tren CHI dong duoc 1 tham chieu DatagramSocket, KHONG giai phong that
        // su Agent/cong UDP o duoi. Thieu vong lap nay, MOI phong da tung ket
        // noi xong voi it nhat 1 peer se ro ri vinh vien cong UDP cua peer do
        // ngay ca sau leave() - xac nhan that bang RoomSessionLeaveReleasesEstablishedIcePortsTest.
        for (IceP2pConnectionEstablisher establisher : connectedEstablishers.values()) {
            try {
                establisher.dispose();
            } catch (RuntimeException e) {
                // Tuong tu - 1 establisher loi khi giai phong khong duoc chan
                // viec giai phong cac establisher con lai.
            }
        }
        connectedEstablishers.clear();
        for (IceP2pConnectionEstablisher establisher : pendingEstablishers.values()) {
            try {
                establisher.dispose();
            } catch (RuntimeException e) {
                // Tuong tu - 1 establisher loi khi giai phong khong duoc chan
                // viec giai phong cac establisher con lai.
            }
        }
        pendingEstablishers.clear();
        signalingClient.disconnect();
    }

    /**
     * Ngat HAN ket noi voi {@code peerId} va chan peer nay trong suot phien: dong {@link PeerConnection},
     * giai phong Agent ICE (cong UDP), huy phien ICE dang cho, va tu nay bo qua moi OFFER / PEER_LIST /
     * ICE hoan tat tre lien quan toi peerId nay. KHONG goi {@link #onPeerLeft} - lop goi tu biet minh vua
     * ngat ai va tu don trang thai cua no. Peer van con trong phong tren server (server khong biet mat khau
     * phong), chi la khong con duong P2P nao toi minh.
     */
    public void disconnectPeer(String peerId) {
        if (peerId == null) {
            return;
        }
        blockedPeers.add(peerId);
        LOG.info(() -> "Ngat va chan peer=" + peerId + " trong phien nay");
        IceP2pConnectionEstablisher pending = pendingEstablishers.remove(peerId);
        if (pending != null) {
            disposeQuietly(pending);
        }
        PeerConnection connection = peers.remove(peerId);
        if (connection != null) {
            try {
                connection.close();
            } catch (RuntimeException e) {
                // Van phai giai phong establisher ben duoi.
            }
        }
        IceP2pConnectionEstablisher established = connectedEstablishers.remove(peerId);
        if (established != null) {
            disposeQuietly(established);
        }
    }

    /** {@code true} neu {@code peerId} da bi {@link #disconnectPeer} trong phien nay. */
    public boolean isBlocked(String peerId) {
        return peerId != null && blockedPeers.contains(peerId);
    }

    private static void disposeQuietly(IceP2pConnectionEstablisher establisher) {
        try {
            establisher.dispose();
        } catch (RuntimeException e) {
            // Giai phong 1 establisher loi khong duoc lam hong viec ngat ket noi.
        }
    }

    /** Goi khi 1 peer moi da hoan tat CA ICE lan trao khoa ECDH - {@code connection.send(...)} dung duoc ngay. */
    public void onPeerJoined(Consumer<PeerConnection> handler) {
        this.onPeerJoinedHandler = handler;
    }

    /** Goi khi 1 peer roi phong (PEER_LEFT tu signaling server). */
    public void onPeerLeft(Consumer<String> handler) {
        this.onPeerLeftHandler = handler;
    }

    /** Goi khi thiet lap ICE voi 1 peer that bai han (khong tim duoc duong truyen). */
    public void onConnectionFailed(BiConsumer<String, Throwable> handler) {
        this.onConnectionFailedHandler = handler;
    }

    /** Dang ky nhan {@link Envelope} theo dung {@code type}, tu BAT KY peer nao. Co the goi nhieu lan cho cung 1 type. */
    public void onEnvelope(EnvelopeType type, BiConsumer<String, Envelope> handler) {
        envelopeHandlers.computeIfAbsent(type, t -> new CopyOnWriteArrayList<>()).add(handler);
    }

    /** Gui toi TAT CA peer dang co trong phong (nhom). */
    public void broadcast(EnvelopeType type, Object payload) {
        for (PeerConnection connection : peers.values()) {
            try {
                connection.send(type, payload);
            } catch (RuntimeException e) {
                // 1 peer gui that bai (vd socket cua no vua dong dung luc dang broadcast,
                // hoac DataChannel.send() nem loi mang) KHONG duoc lam dung vong lap va
                // chan viec gui toi cac peer con lai - dung nguyen tac H.1 da ap dung
                // xuyen suot du an (vd broadcastToOthers o SignalingWebSocketHandler,
                // handlePeerList o chinh lop nay). Truoc day loi nay se thoat thang ra
                // ngoai broadcast(), khien CAC PEER SAU peer loi trong vong lap khong
                // bao gio nhan duoc broadcast, du ban than ho hoan toan khoe manh.
                notifyConnectionFailed(connection.getPeerId(), e);
            }
        }
    }

    /** Gui toi DUNG 1 peer (dung cho direct message hoac dieu khien). */
    public void sendTo(String peerId, EnvelopeType type, Object payload) {
        sendTo(peerId, type, null, payload);
    }

    /** Gui toi mot peer voi namespace logic (group hoac direct message). */
    public void sendTo(String peerId, EnvelopeType type, String namespace, Object payload) {
        PeerConnection connection = peers.get(peerId);
        if (connection == null) {
            throw new IllegalArgumentException("Khong co ket noi voi peer " + peerId + " (chua ket noi xong hoac da roi phong)");
        }
        connection.send(type, namespace, payload);
    }

    /**
     * {@code true} neu {@code peerId} dang o trong phong: server da bao qua PEER_LIST / PEER_JOINED va
     * chua bao PEER_LEFT, hoac dang co ket noi P2P voi minh.
     */
    public boolean isInRoom(String peerId) {
        return peerId != null && (announcedPeers.containsKey(peerId) || peers.containsKey(peerId));
    }

    /** Danh sach peerId da ket noi xong (khong bao gom cac phien ICE dang cho). */
    public Collection<String> getPeerIds() {
        return List.copyOf(peers.keySet());
    }

    /**
     * CHI DUNG CHO TEST (package-private, khong phai API cong khai): {@code true}
     * neu {@code peerId} van con 1 phien ICE dang cho trong {@link #pendingEstablishers} -
     * dung de xac nhan KHONG co establisher nao bi "mo coi" (ro ri UDP socket)
     * sau khi 1 loi voi DUNG peer do da duoc xu ly xong, thay vi chi tin vao doc
     * code. Kiem tra dung 1 peerId (khong phai tong so luong) vi cac peer KHAC
     * trong cung phong van co the con dang ICE that (chua COMPLETED) tai cung
     * thoi diem - do khong phai ro ri, chi la dang xu ly binh thuong.
     */
    boolean hasPendingEstablisherFor(String peerId) {
        return pendingEstablishers.containsKey(peerId);
    }

    /**
     * Lay {@link PeerConnection} da ket noi xong voi {@code peerId}, hoac null.
     * Client dung de lay khoa ECDH cua phien khi xac thuc {@code PEER_IDENTITY};
     * test dung de mo phong loi cuc bo (vd goi {@code close()} truc tiep).
     */
    public PeerConnection getPeerConnection(String peerId) {
        return peers.get(peerId);
    }

    /**
     * Ket noi voi {@code peerId} co di qua TURN relay khong ({@code IceConnectionStats.usingRelay()}).
     * Rong neu chua ket noi xong qua ICE that (vd kenh loopback trong test).
     */
    public java.util.Optional<Boolean> isRelayed(String peerId) {
        IceP2pConnectionEstablisher establisher = connectedEstablishers.get(peerId);
        return establisher == null
                ? java.util.Optional.empty()
                : establisher.getStats().map(com.datn.chatp2p.p2p.ice.IceConnectionStats::usingRelay);
    }

    /**
     * Nhan tai khoan TURN server cap cho minh trong PEER_LIST / PEER_JOINED. Phai goi TRUOC khi tao ICE agent
     * trong cung ban tin, de agent dung tai khoan moi nhat (tai khoan cu co the da qua han 30 phut). Agent da tao
     * khong bi anh huong: coturn chi kiem tra han luc mo phien relay.
     */
    private void adoptTurn(SignalMessage.TurnCredentials turn) {
        if (fixedTurn || turn == null || turn.getHost() == null || turn.getHost().isBlank()
                || turn.getUsername() == null || turn.getPassword() == null || turn.getPort() <= 0
                || turn.getPort() > 65535) {
            return;
        }
        try {
            turnServers = List.of(new TurnServerConfig(
                    new TransportAddress(turn.getHost(), turn.getPort(), org.ice4j.Transport.UDP),
                    turn.getUsername(), turn.getPassword()));
            LOG.info(() -> "Nhan tai khoan TURN tam thoi tu server: " + turn.getHost() + ":" + turn.getPort()
                    + ", het han sau " + turn.getTtlSeconds() / 60 + " phut, mat khau="
                    + com.datn.chatp2p.common.log.SecretLogging.reveal(turn.getPassword()));
        } catch (RuntimeException e) {
            LOG.warning(() -> "Bo qua tai khoan TURN khong hop le tu server: " + e.getMessage());
        }
    }

    /** TURN hien dang dung cho ICE agent moi (cho test). */
    List<TurnServerConfig> currentTurnServers() {
        return turnServers;
    }

    private void handlePeerList(SignalMessage message) {
        adoptTurn(message.getTurn());
        for (SignalMessage.PeerInfo info : message.getPeers()) {
            if (info.getPeerId() != null) {
                announcedPeers.put(info.getPeerId(), info);
            }
            if (isBlocked(info.getPeerId())) {
                // PEER_LIST lai den sau khi signaling tu ket noi lai va gui lai JOIN.
                LOG.info(() -> "Bo qua peer da bi chan trong PEER_LIST: " + info.getPeerId());
                continue;
            }
            try {
                connectAsOfferer(info.getPeerId(), info.getUserName());
            } catch (RuntimeException e) {
                // 1 peer loi (vd het cong UDP cho ICE) khong duoc chan cac peer con lai
                // trong cung PEER_LIST - dung nguyen tac da ap dung o SignalingWebSocketHandler
                // (Tai-lieu-ky-thuat.md Phan H.1). failConnection() cung tu don dep
                // establisher da tao (neu co) truoc khi bao loi - xem javadoc cua no.
                failConnection(info.getPeerId(), e);
            }
        }
    }

    private void handlePeerJoinedNotice(SignalMessage message) {
        // Chi la thong bao "co peer moi vao sau minh" - HO se tu gui OFFER (ho thay
        // minh qua PEER_LIST cua chinh ho), minh chi ghi nho ten hien thi de gan
        // vao PeerConnection luc handleOffer/onIceConnected, KHONG tu goi offer o day.
        // Kem tai khoan TURN moi cho minh: OFFER cua nguoi moi toi ngay sau, agent tao luc do se dung no.
        adoptTurn(message.getTurn());
        pendingUserNames.put(message.getFromPeerId(), message.getUserName());
        if (message.getFromPeerId() != null) {
            announcedPeers.put(message.getFromPeerId(), new SignalMessage.PeerInfo(message.getFromPeerId(),
                    message.getUserName(), message.getAuthenticated(), message.getIdentityKey()));
        }
    }

    private void handlePeerLeftNotice(SignalMessage message) {
        String peerId = message.getFromPeerId();
        pendingUserNames.remove(peerId);
        announcedPeers.remove(peerId);

        IceP2pConnectionEstablisher pendingEstablisher = pendingEstablishers.remove(peerId);
        if (pendingEstablisher != null) {
            pendingEstablisher.dispose();
        }

        PeerConnection removed = peers.remove(peerId);
        if (removed != null) {
            removed.close();
            // Xem javadoc connectedEstablishers - PHAI dispose() rieng, removed.close()
            // khong du de giai phong that su cong UDP cua peer nay.
            IceP2pConnectionEstablisher establisher = connectedEstablishers.remove(peerId);
            if (establisher != null) {
                establisher.dispose();
            }
            Consumer<String> handler = onPeerLeftHandler;
            if (handler != null) {
                handler.accept(peerId);
            }
        }
    }

    /**
     * Tao 1 {@link IceP2pConnectionEstablisher} moi cho {@code peerId}, dang ky vao
     * {@link #pendingEstablishers} va gan san 2 callback {@code onConnected}/{@code onFailed}
     * dung chung cho ca 2 vai tro (offerer lan answerer - {@link #connectAsOfferer} va
     * {@link #handleOffer} truoc day tu lap lai y het doan nay).
     */
    private IceP2pConnectionEstablisher createEstablisherFor(String peerId, String userName) {
        IceP2pConnectionEstablisher establisher = new IceP2pConnectionEstablisher(stunServers, turnServers);
        // QUAN TRONG (bao mat): pendingEstablishers.put() tra ve GIA TRI CU neu da
        // co san 1 establisher dang cho cho DUNG peerId nay (vd 1 peer gui lai OFFER
        // lan 2 truoc khi lan dau kip hoan tat - do bug o phia ho, hoac CO Y tan
        // cong DoS: gui lien tiep nhieu OFFER toi CUNG 1 nan nhan de chiem het dai
        // cong UDP cua nan nhan, dai cong nay huu han - Tai-lieu-ky-thuat.md Phan
        // H.2 da xac nhan signaling KHONG gioi han toc do/xac thuc ban tin, nen
        // khong co gi ngan 1 peer gui OFFER lien tuc). Neu khong dispose() gia tri
        // cu truoc khi ghi de, establisher do se "mo coi" vinh vien - ro ri 1 UDP
        // socket moi lan bi ghi de, du dai cong co rong bao nhieu cung se can kiet
        // neu ke tan cong gui du nhieu OFFER.
        IceP2pConnectionEstablisher previous = pendingEstablishers.put(peerId, establisher);
        if (previous != null) {
            previous.dispose();
        }
        establisher.onConnected(channel -> onIceConnected(peerId, userName, channel, establisher));
        establisher.onFailed(error -> handleIceFailed(peerId, error));
        return establisher;
    }

    private void connectAsOfferer(String peerId, String userName) {
        LOG.info(() -> "ICE signaling: creating OFFER for peer=" + peerId);
        IceP2pConnectionEstablisher establisher = createEstablisherFor(peerId, userName);

        var offer = establisher.createOffer();
        LOG.info(() -> "ICE signaling: sending OFFER to peer=" + peerId
                + ", candidates=" + offer.candidates().size());
        signalingClient.sendOffer(peerId, toJson(offer));
    }

    private void handleOffer(SignalMessage message) {
        String peerId = message.getFromPeerId();
        if (isBlocked(peerId)) {
            LOG.warning("ICE signaling: bo qua OFFER tu peer da bi chan=" + peerId);
            return;
        }
        try {
            var offer = fromJson(message.getPayload(), IceOfferPayload.class);
            LOG.info(() -> "ICE signaling: OFFER received from peer=" + peerId
                    + ", candidates=" + offer.candidates().size());
            String userName = pendingUserNames.get(peerId);

            IceP2pConnectionEstablisher establisher = createEstablisherFor(peerId, userName);

            var answer = establisher.createAnswer(offer);
            LOG.info(() -> "ICE signaling: sending ANSWER to peer=" + peerId
                    + ", candidates=" + answer.candidates().size());
            signalingClient.sendAnswer(peerId, toJson(answer));
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "ICE signaling: failed to handle OFFER from peer=" + peerId, e);
            // OFFER hong (JSON/candidate sai dinh dang) hoac ICE khoi tao that bai - chi
            // bo qua dung peer nay, khong duoc lam sap ca luong xu ly ban tin cua RoomSession.
            failConnection(peerId, e);
        }
    }

    private void handleAnswer(SignalMessage message) {
        String peerId = message.getFromPeerId();
        IceP2pConnectionEstablisher establisher = pendingEstablishers.get(peerId);
        if (establisher == null) {
            LOG.warning("ICE signaling: ANSWER ignored because no pending establisher, peer=" + peerId);
            return; // Khong khop phien ICE nao dang cho (vd peer da roi phong truoc do) - bo qua.
        }
        try {
            var answer = fromJson(message.getPayload(), IceAnswerPayload.class);
            LOG.info(() -> "ICE signaling: ANSWER received from peer=" + peerId
                    + ", candidates=" + answer.candidates().size());
            establisher.acceptAnswer(answer);
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "ICE signaling: failed to handle ANSWER from peer=" + peerId, e);
            failConnection(peerId, e);
        }
    }

    /**
     * Xu ly 1 loi ket noi voi {@code peerId}: don dep establisher dang do dang
     * (neu con) roi bao ra ngoai qua {@link #onConnectionFailed}. Goi chung boi
     * CA 4 nhanh loi khac nhau trong lop nay (loi parse OFFER/ANSWER trong
     * {@link #handlePeerList}/{@link #handleOffer}/{@link #handleAnswer}, va
     * ICE THAT SU bao FAILED trong {@link #handleIceFailed}) - truoc day 4 noi
     * nay tu lap lai y het 2 dong nay, mot 1 lan (trong {@link #handleIceFailed})
     * quen mat goi dispose() gay ro ri UDP socket that (dai cong ICE rat hep -
     * xem lich su sua loi o {@link #handleIceFailed}), gop lai o day tranh lap
     * lai sai lam tuong tu trong tuong lai.
     */
    private void failConnection(String peerId, Throwable error) {
        cleanupFailedEstablisher(peerId);
        notifyConnectionFailed(peerId, error);
    }

    /** Go 1 phien ICE dang do dang (da that bai giua chung) khoi {@link #pendingEstablishers} va giai phong tai nguyen. */
    private void cleanupFailedEstablisher(String peerId) {
        IceP2pConnectionEstablisher establisher = pendingEstablishers.remove(peerId);
        if (establisher != null) {
            establisher.dispose();
        }
    }

    /**
     * Goi khi ICE thanh cong voi {@code peerId} - CHU Y: chay tren THREAD RIENG
     * cua ice4j (khong dong bo voi thread ma app goi {@link #leave()}), nen
     * hoan toan co the toi SAU KHI leave() da chay xong (do ICE hoan tat qua
     * mang that, do tre RTT thuong lon hon rat nhieu so voi leave() don dep
     * trong bo nho). Doi tam nhin tu private sang goi-rieng (package-private)
     * CHI de test co the mo phong dung truong hop nay 1 cach xac dinh (khong
     * phu thuoc timing/flaky) - xem RoomSessionLateIceCallbackAfterLeaveTest.
     */
    void onIceConnected(String peerId, String userName, DataChannel channel, IceP2pConnectionEstablisher establisher) {
        pendingEstablishers.remove(peerId);

        if (left) {
            // leave() da chay xong (hoac dang chay) truoc khi callback nay toi -
            // KHONG duoc them PeerConnection moi vao 1 phong da roi, chi con
            // dong not channel/establisher vua nhan de khong ro ri chinh chung.
            channel.close();
            establisher.dispose();
            return;
        }
        if (isBlocked(peerId)) {
            // ICE cua peer vua bi ngat hoan tat tre - khong duoc mo lai duong.
            channel.close();
            establisher.dispose();
            return;
        }

        KeyPair ecdhKeyPair = KeyExchangeService.generateKeyPair();
        PeerConnection connection = new PeerConnection(
                peerId,
                channel,
                ecdhKeyPair,
                this::dispatchEnvelope,
                () -> notifyPeerJoined(peerId));
        connection.setCustomUsername(userName);
        SignalMessage.PeerInfo announced = announcedPeers.get(peerId);
        if (announced != null) {
            connection.setServerAccountInfo(announced.getAuthenticated(), announced.getIdentityKey());
        }

        // QUAN TRONG (bao mat - cung 1 lop lo hong voi createEstablisherFor(), xem
        // javadoc cua no): peers.put() tra ve GIA TRI CU neu peerId nay DA co san 1
        // PeerConnection dang hoat dong (vd 1 phien ICE THU HAI hoan tat that duoi
        // CUNG peerId - do bug ket noi lai khong LEAVE truoc, hoac co y gia mao,
        // Tai-lieu-ky-thuat.md Phan H.2 da xac nhan signaling khong xac thuc/gioi
        // han ai duoc dung peerId nao). Neu khong dong() gia tri cu truoc khi ghi
        // de, ket noi CU se "mo coi" vinh vien (ro ri socket/thread that) VA moi
        // sendTo()/broadcast() sau do se am tham bi chuyen huong sang ket noi MOI -
        // 1 dang "chiem quyen ket noi" (connection hijack) - da xac nhan THAT bang
        // RoomSessionEstablishedConnectionOverwriteSecurityTest (BindException khi
        // co bind lai dung cong cua ket noi cu, truoc khi co dong() nay).
        //
        // LUU Y QUAN TRONG HON: rieng connection.close() (dong PeerConnection cu)
        // KHONG DU de giai phong that su cong UDP - xem javadoc connectedEstablishers.
        // PHAI dispose() ca establisher cu tuong ung, KHONG chi dong PeerConnection -
        // da xac nhan that (van con BindException) khi ban dau chi sua rieng dong tren.
        PeerConnection previous = peers.put(peerId, connection);
        if (previous != null) {
            previous.close();
        }
        IceP2pConnectionEstablisher previousEstablisher = connectedEstablishers.put(peerId, establisher);
        if (previousEstablisher != null) {
            previousEstablisher.dispose();
        }
        if (isBlocked(peerId)) {
            // disconnectPeer() chay xen giua luc kiem tra o tren va luc put() - dong lai ngay.
            disconnectPeer(peerId);
            return;
        }
        if (previous != null) {
            // BAO MAT: ket noi moi duoi CUNG peerId la 1 phien ECDH MOI, chua chung minh gi ca. Tang tren
            // (P2pChatSession) giu trang thai "da qua ROOM_PROOF" va "da xac thuc PEER_IDENTITY" theo
            // peerId va chi xoa khi nhan su kien roi phong - neu khong bao, ket noi thay the (vd do
            // signaling server gia mao OFFER) se THUA HUONG trang thai tin cay cua ket noi cu, UI van
            // hien VERIFIED trong khi tin nhan duoc ma hoa toi 1 khoa ECDH chua xac thuc. Bao "peer da
            // roi phong" cho ket noi CU de tang tren xoa sach trang thai; ket noi moi phai chung minh lai
            // tu dau (ROOM_PROOF + PEER_IDENTITY) khi trao khoa xong.
            Consumer<String> leftHandler = onPeerLeftHandler;
            if (leftHandler != null) {
                leftHandler.accept(peerId);
            }
        }
        connection.sendEcdhPublicKey();
    }

    private void notifyPeerJoined(String peerId) {
        PeerConnection connection = peers.get(peerId);
        if (connection == null) {
            return; // Peer co the da roi phong ngay trong luc dang trao khoa ECDH.
        }
        Consumer<PeerConnection> handler = onPeerJoinedHandler;
        if (handler != null) {
            handler.accept(connection);
        }
    }

    private void dispatchEnvelope(PeerConnection from, Envelope envelope) {
        List<BiConsumer<String, Envelope>> handlersForType = envelopeHandlers.get(envelope.type());
        if (handlersForType == null) {
            return;
        }
        for (BiConsumer<String, Envelope> handler : handlersForType) {
            try {
                handler.accept(from.getPeerId(), envelope);
            } catch (RuntimeException e) {
                // onEnvelope() cho phep dang ky NHIEU handler cho CUNG 1 EnvelopeType
                // (xem javadoc cua no) - vd 1 handler "ghi log" va 1 handler rieng "cap
                // nhat UI" cung dang ky cho EnvelopeType.MESSAGE. Neu 1 handler co bug va
                // nem loi, KHONG duoc de no chan cac handler CON LAI dang ky cho cung
                // type nay - dung nguyen tac H.1 da ap dung xuyen suot du an (vd
                // broadcastToOthers o SignalingWebSocketHandler, RoomSession.broadcast()).
                // Loi nay se van duoc P2pDataChannel bat lai o tang duoi (khong lam chet
                // vong lap nhan), nhung neu khong bat rieng o day, handler thu 2 tro di
                // se KHONG bao gio chay cho DUNG ban tin nay - mat mat am tham, kho phat
                // hien vi khong co dau hieu loi nao lo ra ngoai.
            }
        }
    }

    private void handleIceFailed(String peerId, Throwable error) {
        // ICE THAT SU bao FAILED (vd sau NAT doi xung khong xuyen qua duoc, mang
        // that su khong thong) - truoc day nhanh nay QUEN goi dispose() (khac voi
        // 3 nhanh loi kia), ro ri UDP socket that cua Agent (dai cong ICE rat
        // hep) moi lan that bai, cuoi cung can kiet ca dai cong. Da gop chung vao
        // failConnection() de tranh lap lai sai lam tuong tu.
        failConnection(peerId, error);
    }

    /** Bao loi ket noi voi 1 peer cu the ra ngoai qua {@link #onConnectionFailed} (khong lam gi neu chua ai dang ky nghe). */
    private void notifyConnectionFailed(String peerId, Throwable error) {
        LOG.log(Level.WARNING, "ICE connection failed for peer=" + peerId, error);
        BiConsumer<String, Throwable> handler = onConnectionFailedHandler;
        if (handler != null) {
            handler.accept(peerId, error);
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Khong serialize duoc " + value.getClass().getSimpleName(), e);
        }
    }

    private <T> T fromJson(String json, Class<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (IOException e) {
            throw new IllegalArgumentException("Khong parse duoc JSON thanh " + type.getSimpleName(), e);
        }
    }
}
