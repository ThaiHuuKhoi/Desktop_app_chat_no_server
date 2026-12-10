package com.datn.chatp2p.p2p.signaling;

import com.datn.chatp2p.signaling.SignalingServerApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Ket noi toi server chet LANG LE (may ngu roi thuc day, router treo): TCP van "mo" nhung khong con goi nao di
 * qua, nen {@code onClose}/{@code onError} khong bao gio duoc goi. Mo phong bang 1 proxy TCP dung giua client
 * va server that, den luc thi am tham vut moi byte (khong dong ket noi).
 *
 * <p>Truoc day client tuong van ket noi mai mai. Nay client tu hoi tham server, im lang qua han thi tu dong
 * ket noi lai - va nho "ma noi lai", server (van con giu ket noi cu) thay session cu, Bob khong thay Alice roi
 * phong.
 */
class WebSocketSignalingClientSilentDropTest {

    @Test
    void clientNoticesSilentlyDeadConnectionAndRejoinsWithoutRoomNoticing() throws Exception {
        ConfigurableApplicationContext server = new SpringApplicationBuilder(SignalingServerApplication.class)
                .run("--server.port=0", "--chat-p2p.auth.required=false");
        int serverPort = ((ServletWebServerApplicationContext) server).getWebServer().getPort();
        try (BlackHoleProxy proxy = new BlackHoleProxy(serverPort)) {
            WebSocketSignalingClient alice = new WebSocketSignalingClient(
                    Duration.ofMillis(200), Duration.ofMillis(1500));
            List<WebSocketSignalingClient.ConnectionState> aliceStates = new CopyOnWriteArrayList<>();
            CountDownLatch aliceReconnecting = new CountDownLatch(1);
            alice.onConnectionStateChanged(state -> {
                aliceStates.add(state);
                if (state == WebSocketSignalingClient.ConnectionState.RECONNECTING) {
                    aliceReconnecting.countDown();
                }
            });
            AtomicInteger alicePeerLists = new AtomicInteger();
            CountDownLatch aliceFirstList = new CountDownLatch(1);
            CountDownLatch aliceSecondList = new CountDownLatch(2);
            CopyOnWriteArrayList<String> aliceRejections = new CopyOnWriteArrayList<>();
            alice.onPeerList(message -> {
                alicePeerLists.incrementAndGet();
                aliceFirstList.countDown();
                aliceSecondList.countDown();
            });
            alice.onJoinRejected(message -> aliceRejections.add(message.getPayload()));

            WebSocketSignalingClient bob = new WebSocketSignalingClient();
            CountDownLatch bobSawAlice = new CountDownLatch(1);
            AtomicInteger bobSawAliceLeave = new AtomicInteger();
            bob.onPeerJoined(message -> bobSawAlice.countDown());
            bob.onPeerLeft(message -> bobSawAliceLeave.incrementAndGet());

            try {
                bob.connect("ws://localhost:" + serverPort, "phong-ngu", "bob", "Bob");
                alice.connect("ws://localhost:" + proxy.port(), "phong-ngu", "alice", "Alice");
                assertTrue(aliceFirstList.await(5, TimeUnit.SECONDS), "Alice phai vao phong lan dau");
                assertTrue(bobSawAlice.await(5, TimeUnit.SECONDS), "Bob phai thay Alice vao");

                // May Alice "ngu": moi byte tren ket noi hien tai bi nuot, nhung khong ai dong ket noi.
                proxy.silenceExistingConnections();

                assertTrue(aliceReconnecting.await(5, TimeUnit.SECONDS),
                        "Alice phai tu phat hien ket noi chet lang le va chuyen sang RECONNECTING");
                assertTrue(aliceSecondList.await(10, TimeUnit.SECONDS),
                        "Alice phai tu ket noi lai va vao lai phong (nhan PEER_LIST lan 2)");
                assertTrue(aliceRejections.isEmpty(), "Khong duoc bi tu choi (vd DUPLICATE_PEER): " + aliceRejections);

                Thread.sleep(300); // cho moi thong bao (neu co) kip toi Bob
                assertEquals(0, bobSawAliceLeave.get(), "Bob khong duoc thay Alice roi phong");
                assertEquals(2, alicePeerLists.get());
            } finally {
                alice.disconnect();
                bob.disconnect();
            }
        } finally {
            server.close();
        }
    }

    @Test
    void healthyIdleConnectionIsNotDroppedByHeartbeat() throws Exception {
        ConfigurableApplicationContext server = new SpringApplicationBuilder(SignalingServerApplication.class)
                .run("--server.port=0", "--chat-p2p.auth.required=false");
        int serverPort = ((ServletWebServerApplicationContext) server).getWebServer().getPort();
        WebSocketSignalingClient alice = new WebSocketSignalingClient(Duration.ofMillis(200), Duration.ofMillis(1000));
        List<WebSocketSignalingClient.ConnectionState> states = new CopyOnWriteArrayList<>();
        alice.onConnectionStateChanged(states::add);
        try {
            alice.connect("ws://localhost:" + serverPort, "phong-yen-tinh", "alice", "Alice");

            // Khong ai nhan gi trong 4 lan nguong im lang: chi co Ping/Pong giu ket noi.
            Thread.sleep(4000);

            assertEquals(List.of(WebSocketSignalingClient.ConnectionState.CONNECTED), states,
                    "Ket noi khoe (server tra Pong) khong duoc bi coi la chet");
        } finally {
            alice.disconnect();
            server.close();
        }
    }

    /** Proxy TCP chuyen tiep 2 chieu; {@link #silenceExistingConnections()} vut moi byte tren cac ket noi hien co. */
    static final class BlackHoleProxy implements AutoCloseable {
        private final ServerSocket listener = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        private final int targetPort;
        private final List<Link> links = new CopyOnWriteArrayList<>();

        BlackHoleProxy(int targetPort) throws IOException {
            this.targetPort = targetPort;
            Thread acceptor = new Thread(this::acceptLoop, "black-hole-proxy-accept");
            acceptor.setDaemon(true);
            acceptor.start();
        }

        int port() {
            return listener.getLocalPort();
        }

        void silenceExistingConnections() {
            links.forEach(link -> link.silenced = true);
        }

        /** Dong han cac ket noi hien co (vd server khoi dong lai): client nhan duoc su kien dong ngay. */
        void dropExistingConnections() {
            for (Link link : links) {
                closeQuietly(link.client);
                closeQuietly(link.upstream);
            }
            links.clear();
        }

        private void acceptLoop() {
            while (!listener.isClosed()) {
                try {
                    Socket client = listener.accept();
                    Socket upstream = new Socket(InetAddress.getLoopbackAddress(), targetPort);
                    Link link = new Link(client, upstream);
                    links.add(link);
                    pump(link, client, upstream);
                    pump(link, upstream, client);
                } catch (IOException e) {
                    return;
                }
            }
        }

        private static void pump(Link link, Socket from, Socket to) {
            Thread thread = new Thread(() -> {
                byte[] buffer = new byte[8192];
                try {
                    InputStream in = from.getInputStream();
                    OutputStream out = to.getOutputStream();
                    int read;
                    while ((read = in.read(buffer)) >= 0) {
                        if (!link.silenced) {
                            out.write(buffer, 0, read);
                            out.flush();
                        }
                    }
                } catch (IOException ignored) {
                    // 1 dau da dong
                } finally {
                    // Mang chet that thi goi dong ket noi cung khong toi duoc dau kia: chi chuyen viec dong khi
                    // duong chua bi nuot.
                    if (!link.silenced) {
                        closeQuietly(to);
                        closeQuietly(from);
                    }
                }
            }, "black-hole-proxy-pump");
            thread.setDaemon(true);
            thread.start();
        }

        private static void closeQuietly(Socket socket) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // da dong
            }
        }

        @Override
        public void close() throws IOException {
            listener.close();
            for (Link link : links) {
                closeQuietly(link.client);
                closeQuietly(link.upstream);
            }
        }

        private static final class Link {
            final Socket client;
            final Socket upstream;
            volatile boolean silenced;

            Link(Socket client, Socket upstream) {
                this.client = client;
                this.upstream = upstream;
            }
        }
    }
}
