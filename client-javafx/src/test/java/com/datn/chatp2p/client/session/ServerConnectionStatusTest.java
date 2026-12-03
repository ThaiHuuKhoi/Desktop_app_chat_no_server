package com.datn.chatp2p.client.session;

import com.datn.chatp2p.common.model.ChatMessage;
import com.datn.chatp2p.signaling.SignalingServerApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Giao dien phai biet luc dang mat ket noi toi server (de hien dai "Dang ket noi lai...") va luc da co lai.
 * Truoc day WebSocketSignalingClient co trang thai RECONNECTING nhung P2pChatSession khong nghe, nen man hinh
 * khong hien gi khac thuong. Kich ban: vao phong -> server sap -> server song lai tren cung cong.
 */
class ServerConnectionStatusTest {

    @Test
    void listenerIsToldWhenServerConnectionIsLostAndBack() throws Exception {
        System.setProperty("user.home", Files.createTempDirectory("chat-p2p-status").toString());
        int port = freePort();
        String serverUri = "ws://localhost:" + port;
        ConfigurableApplicationContext server = startServer(port);

        List<Boolean> changes = new CopyOnWriteArrayList<>();
        P2pChatSession session = new P2pChatSession(new RoomConfig("Alice", "it-status-" + System.nanoTime(),
                serverUri, "", ""));
        try {
            session.start(new StatusRecorder(changes));
            assertTrue(await(() -> changes.contains(Boolean.TRUE), 10), "Phai bao da ket noi luc vao phong");

            server.close(); // server sap bat thuong
            assertTrue(await(() -> changes.contains(Boolean.FALSE), 10),
                    "Phai bao mat ket noi toi server; da nhan: " + changes);

            server = startServer(port);
            assertTrue(await(() -> changes.lastIndexOf(Boolean.TRUE) > changes.indexOf(Boolean.FALSE), 30),
                    "Phai bao da ket noi lai sau khi server song lai; da nhan: " + changes);
        } finally {
            session.leave();
            server.close();
        }
        int sizeAfterLeave = changes.size();
        Thread.sleep(300);
        assertEquals(sizeAfterLeave, changes.size(), "Chu dong roi phong thi khong bao them gi");
    }

    private static final class StatusRecorder implements ChatSessionListener {
        private final List<Boolean> changes;

        StatusRecorder(List<Boolean> changes) {
            this.changes = changes;
        }

        @Override
        public void onServerConnectionChanged(boolean connected) {
            changes.add(connected);
        }

        @Override
        public void onPeerJoined(SessionPeer peer) {
        }

        @Override
        public void onPeerLeft(String peerId) {
        }

        @Override
        public void onMessageReceived(ChatMessage message) {
        }

        @Override
        public void onPeerConnectionFailed(String peerId, String reason) {
        }
    }

    private static ConfigurableApplicationContext startServer(int port) {
        ConfigurableApplicationContext context = new SpringApplicationBuilder(SignalingServerApplication.class)
                .run("--server.port=" + port, "--chat-p2p.auth.required=false");
        int actual = ((ServletWebServerApplicationContext) context).getWebServer().getPort();
        if (actual != port) {
            throw new IllegalStateException("Server khoi dong sai cong: " + actual);
        }
        return context;
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static boolean await(BooleanSupplier condition, int seconds) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        while (System.nanoTime() < deadline) {
            if (condition.getAsBoolean()) {
                return true;
            }
            Thread.sleep(50);
        }
        return condition.getAsBoolean();
    }
}
