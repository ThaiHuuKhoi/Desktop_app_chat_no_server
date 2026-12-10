package com.datn.chatp2p.p2p;

import com.datn.chatp2p.common.signal.SignalMessage;
import com.datn.chatp2p.common.signal.SignalType;
import com.datn.chatp2p.p2p.ice.TurnServerConfig;
import com.datn.chatp2p.p2p.signaling.SignalingClient;
import org.ice4j.Transport;
import org.ice4j.TransportAddress;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** RoomSession lay tai khoan TURN server gui kem PEER_LIST / PEER_JOINED cho cac ICE agent tao sau do. */
class RoomSessionTurnFromSignalingTest {

    /** Chi giu lai handler de test tu "gui" ban tin tu server; khong co mang. */
    private static final class CapturingSignaling implements SignalingClient {
        Consumer<SignalMessage> peerList = m -> { };
        Consumer<SignalMessage> peerJoined = m -> { };

        @Override public void connect(String serverUri, String roomId, String peerId, String userName) { }
        @Override public void onPeerJoined(Consumer<SignalMessage> handler) { peerJoined = handler; }
        @Override public void onPeerLeft(Consumer<SignalMessage> handler) { }
        @Override public void onPeerList(Consumer<SignalMessage> handler) { peerList = handler; }
        @Override public void onOffer(Consumer<SignalMessage> handler) { }
        @Override public void onAnswer(Consumer<SignalMessage> handler) { }
        @Override public void onIceCandidate(Consumer<SignalMessage> handler) { }
        @Override public void sendOffer(String toPeerId, String sdp) { }
        @Override public void sendAnswer(String toPeerId, String sdp) { }
        @Override public void sendIceCandidate(String toPeerId, String candidate) { }
        @Override public void disconnect() { }
    }

    private static SignalMessage withTurn(SignalType type, String username, String host, int port) {
        SignalMessage message = new SignalMessage();
        message.setType(type);
        message.setFromPeerId("nguoi-moi");
        message.setUserName("Nguoi moi");
        message.setTurn(new SignalMessage.TurnCredentials(host, port, username, "mat-khau", 1800));
        return message;
    }

    @Test
    void adoptsTurnFromPeerListThenRenewsItFromPeerJoined() {
        CapturingSignaling signaling = new CapturingSignaling();
        RoomSession session = new RoomSession("phong", "toi", "Toi", signaling, List.of(), List.of());
        assertTrue(session.currentTurnServers().isEmpty());

        signaling.peerList.accept(withTurn(SignalType.PEER_LIST, "1000:chat-p2p", "127.0.0.1", 3478));
        assertEquals("1000:chat-p2p", session.currentTurnServers().get(0).username());

        signaling.peerJoined.accept(withTurn(SignalType.PEER_JOINED, "2000:chat-p2p", "127.0.0.1", 3478));
        assertEquals("2000:chat-p2p", session.currentTurnServers().get(0).username(), "Tai khoan moi thay tai khoan cu");
    }

    @Test
    void fixedLocalTurnConfigWins() {
        CapturingSignaling signaling = new CapturingSignaling();
        List<TurnServerConfig> fixed = List.of(new TurnServerConfig(
                new TransportAddress("127.0.0.1", 3479, Transport.UDP), "co-dinh", "x"));
        RoomSession session = new RoomSession("phong", "toi", "Toi", signaling, List.of(), fixed);

        signaling.peerList.accept(withTurn(SignalType.PEER_LIST, "1000:chat-p2p", "127.0.0.1", 3478));

        assertSame(fixed, session.currentTurnServers());
    }

    @Test
    void ignoresMalformedTurn() {
        CapturingSignaling signaling = new CapturingSignaling();
        RoomSession session = new RoomSession("phong", "toi", "Toi", signaling, List.of(), List.of());

        signaling.peerList.accept(withTurn(SignalType.PEER_LIST, "1000:chat-p2p", "127.0.0.1", 0));
        signaling.peerList.accept(withTurn(SignalType.PEER_LIST, "1000:chat-p2p", " ", 3478));
        signaling.peerList.accept(withTurn(SignalType.PEER_LIST, null, "127.0.0.1", 3478));

        assertTrue(session.currentTurnServers().isEmpty());
    }
}
