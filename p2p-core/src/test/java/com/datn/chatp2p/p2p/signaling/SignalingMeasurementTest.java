package com.datn.chatp2p.p2p.signaling;

import com.datn.chatp2p.signaling.SignalingServerApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * So do cho chuong 4 cua bao cao, chi chay khi bat co:
 * <ul>
 *   <li>{@code -Dchatp2p.benchmark=true}: thoi gian phat hien ket noi chet va vao lai phong, dung dung thong so
 *       that cua client (Ping 15 s, im lang 35 s).</li>
 *   <li>{@code -Dchatp2p.load.url=ws://localhost:8080}: giu {@code chatp2p.load.clients} ket noi (mac dinh 200),
 *       moi phong 8 nguoi, trong {@code chatp2p.load.holdSeconds} giay de do RAM/CPU cua server tu ben ngoai.</li>
 * </ul>
 */
class SignalingMeasurementTest {

    @Test
    void reconnectTiming() throws Exception {
        assumeTrue(Boolean.getBoolean("chatp2p.benchmark"), "dat -Dchatp2p.benchmark=true de chay");
        int repeats = Integer.getInteger("chatp2p.benchmark.repeats", 3);
        ConfigurableApplicationContext server = new SpringApplicationBuilder(SignalingServerApplication.class)
                .run("--server.port=0", "--chat-p2p.auth.required=false");
        int serverPort = ((ServletWebServerApplicationContext) server).getWebServer().getPort();
        try {
            for (String kind : List.of("silent", "drop")) {
                for (int run = 1; run <= repeats; run++) {
                    measureOnce(serverPort, kind, run);
                }
            }
        } finally {
            server.close();
        }
    }

    private static void measureOnce(int serverPort, String kind, int run) throws Exception {
        try (WebSocketSignalingClientSilentDropTest.BlackHoleProxy proxy =
                     new WebSocketSignalingClientSilentDropTest.BlackHoleProxy(serverPort)) {
            WebSocketSignalingClient alice = new WebSocketSignalingClient(); // thong so that
            AtomicLong reconnectingAt = new AtomicLong();
            CountDownLatch firstList = new CountDownLatch(1);
            CountDownLatch secondList = new CountDownLatch(2);
            AtomicLong rejoinedAt = new AtomicLong();
            alice.onConnectionStateChanged(state -> {
                if (state == WebSocketSignalingClient.ConnectionState.RECONNECTING) {
                    reconnectingAt.compareAndSet(0, System.nanoTime());
                }
            });
            alice.onPeerList(message -> {
                firstList.countDown();
                if (firstList.getCount() == 0 && secondList.getCount() == 1) {
                    rejoinedAt.set(System.nanoTime());
                }
                secondList.countDown();
            });
            WebSocketSignalingClient bob = new WebSocketSignalingClient();
            AtomicLong bobSawLeave = new AtomicLong();
            bob.onPeerLeft(message -> bobSawLeave.incrementAndGet());
            String room = "do-" + kind + "-" + run;
            try {
                bob.connect("ws://localhost:" + serverPort, room, "bob", "Bob");
                alice.connect("ws://localhost:" + proxy.port(), room, "alice", "Alice");
                assertTrue(firstList.await(10, TimeUnit.SECONDS), "Alice phai vao phong");
                Thread.sleep(1000);
                long cutAt = System.nanoTime();
                if (kind.equals("silent")) {
                    proxy.silenceExistingConnections();
                } else {
                    proxy.dropExistingConnections();
                }
                assertTrue(secondList.await(120, TimeUnit.SECONDS), "Alice phai vao lai phong");
                Thread.sleep(500);
                System.out.printf("MEASURE | reconnect | %-6s | run %d | phat hien %6.2f s | vao lai %6.2f s | Bob thay roi phong: %d%n",
                        kind, run, (reconnectingAt.get() - cutAt) / 1e9, (rejoinedAt.get() - cutAt) / 1e9,
                        bobSawLeave.get());
            } finally {
                alice.disconnect();
                bob.disconnect();
            }
        }
    }

    @Test
    void holdManyConnections() throws Exception {
        String url = System.getProperty("chatp2p.load.url", "");
        assumeTrue(!url.isBlank(), "dat -Dchatp2p.load.url=ws://host:port de chay");
        int clients = Integer.getInteger("chatp2p.load.clients", 200);
        int holdSeconds = Integer.getInteger("chatp2p.load.holdSeconds", 30);
        List<WebSocketSignalingClient> all = new ArrayList<>();
        CountDownLatch joined = new CountDownLatch(clients);
        long start = System.nanoTime();
        try {
            for (int i = 0; i < clients; i++) {
                WebSocketSignalingClient client = new WebSocketSignalingClient();
                client.onPeerList(message -> joined.countDown());
                client.connect(url, "tai-" + (i / 8), "p" + i, "Nguoi " + i);
                all.add(client);
            }
            boolean ok = joined.await(120, TimeUnit.SECONDS);
            System.out.printf("MEASURE | load | %d ket noi, %d da vao phong sau %.2f s%n",
                    clients, clients - joined.getCount(), (System.nanoTime() - start) / 1e9);
            System.out.println("MEASURE | load | READY");
            assertTrue(ok, "moi ket noi phai vao duoc phong");
            Thread.sleep(holdSeconds * 1000L);
        } finally {
            all.forEach(WebSocketSignalingClient::disconnect);
        }
    }
}
