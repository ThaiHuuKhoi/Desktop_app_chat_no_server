package com.datn.chatp2p.signaling.ws;

import com.datn.chatp2p.common.signal.JoinRejectReason;
import com.datn.chatp2p.common.signal.SignalMessage;
import com.datn.chatp2p.common.signal.SignalType;
import com.datn.chatp2p.signaling.room.RoomRegistry;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;

import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Rot Wi-Fi vai giay: client tu ket noi lai va JOIN lai voi CUNG peerId trong khi server chua kip phat hien
 * ket noi cu da chet (heartbeat can toi 35 s). Truoc day server tra DUPLICATE_PEER va client bi day ve sanh.
 * Nay: JOIN mang dung "ma noi lai" thi thay session cu; sai ma (hoac khong co ma) van bi tu choi.
 */
class RejoinAfterNetworkBlipTest {

    private static final String ROOM = "phong";
    private static final String ALICE_KEY = "ma-noi-lai-cua-alice";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RoomRegistry registry = new RoomRegistry();
    private final SignalingWebSocketHandler handler = new SignalingWebSocketHandler(registry, objectMapper);

    @Test
    void reconnectWithSameRejoinKeyReplacesOldSessionWithoutTellingTheRoom() throws Exception {
        FakeWebSocketSession aliceOld = new FakeWebSocketSession("alice-old");
        FakeWebSocketSession bob = new FakeWebSocketSession("bob");
        handler.handleTextMessage(aliceOld, join("alice", ALICE_KEY));
        handler.handleTextMessage(bob, join("bob", "ma-cua-bob"));
        int bobMessagesBefore = bob.getSentMessages().size();

        // Alice rot mang, tu ket noi lai tren ket noi MOI; server van con giu ket noi cu.
        FakeWebSocketSession aliceNew = new FakeWebSocketSession("alice-new");
        handler.handleTextMessage(aliceNew, join("alice", ALICE_KEY));

        SignalMessage reply = lastMessage(aliceNew);
        assertEquals(SignalType.PEER_LIST, reply.getType(), "Dung ma noi lai thi phai vao lai duoc phong");
        assertEquals(List.of("bob"), reply.getPeers().stream().map(SignalMessage.PeerInfo::getPeerId).toList(),
                "PEER_LIST chi gom nguoi khac, khong co chinh Alice");
        assertFalse(aliceOld.isOpen(), "Ket noi cu phai bi dong");
        assertEquals(2, registry.peersInRoom(ROOM).size(), "Van 2 nguoi, khong tang len 3");

        // Ket noi cu dong han (afterConnectionClosed) cung khong duoc bao PEER_LEFT cho Alice nua.
        handler.afterConnectionClosed(aliceOld, CloseStatus.NORMAL);

        assertEquals(bobMessagesBefore, bob.getSentMessages().size(),
                "Bob khong duoc nhan PEER_LEFT hay PEER_JOINED gia - voi ho Alice chua he roi phong");
        assertEquals(2, registry.peersInRoom(ROOM).size(), "Alice van con trong phong sau khi ket noi cu dong");
        assertTrue(registry.isMember(aliceNew, ROOM, "alice"), "Alice nay gan voi ket noi moi");
        assertFalse(registry.isMember(aliceOld, ROOM, "alice"), "Ket noi cu khong con quyen gi");
    }

    @Test
    void newSessionCanRelayToRoomAndOldSessionCannot() throws Exception {
        FakeWebSocketSession aliceOld = new FakeWebSocketSession("alice-old");
        FakeWebSocketSession bob = new FakeWebSocketSession("bob");
        handler.handleTextMessage(aliceOld, join("alice", ALICE_KEY));
        handler.handleTextMessage(bob, join("bob", "ma-cua-bob"));
        FakeWebSocketSession aliceNew = new FakeWebSocketSession("alice-new");
        handler.handleTextMessage(aliceNew, join("alice", ALICE_KEY));
        int bobMessagesBefore = bob.getSentMessages().size();

        handler.handleTextMessage(aliceOld, offer("alice", "bob"));
        assertEquals(bobMessagesBefore, bob.getSentMessages().size(), "Ket noi cu khong duoc relay nua");

        handler.handleTextMessage(aliceNew, offer("alice", "bob"));
        SignalMessage relayed = lastMessage(bob);
        assertEquals(SignalType.OFFER, relayed.getType(), "Ket noi moi relay OFFER binh thuong");
        assertEquals(null, relayed.getRejoinKey(), "Ma noi lai khong bao gio duoc chuyen tiep");
    }

    @Test
    void samePeerIdWithWrongRejoinKeyIsStillRejected() throws Exception {
        FakeWebSocketSession alice = new FakeWebSocketSession("alice");
        handler.handleTextMessage(alice, join("alice", ALICE_KEY));
        FakeWebSocketSession intruder = new FakeWebSocketSession("intruder");

        handler.handleTextMessage(intruder, join("alice", "doan-bua"));

        SignalMessage reply = lastMessage(intruder);
        assertEquals(SignalType.JOIN_REJECTED, reply.getType());
        assertEquals(JoinRejectReason.DUPLICATE_PEER, reply.getPayload());
        assertTrue(alice.isOpen(), "Alice that khong bi anh huong");
        assertTrue(registry.isMember(alice, ROOM, "alice"));
    }

    @Test
    void samePeerIdWithoutRejoinKeyIsStillRejected() throws Exception {
        // Client cu khong gui ma noi lai: giu nguyen hanh vi cu.
        FakeWebSocketSession alice = new FakeWebSocketSession("alice");
        handler.handleTextMessage(alice, join("alice", null));
        FakeWebSocketSession again = new FakeWebSocketSession("again");

        handler.handleTextMessage(again, join("alice", null));

        assertEquals(JoinRejectReason.DUPLICATE_PEER, lastMessage(again).getPayload());
        assertTrue(alice.isOpen());
    }

    @Test
    void reconnectIntoAFullRoomIsNotRejectedAsRoomFull() throws Exception {
        FakeWebSocketSession aliceOld = new FakeWebSocketSession("alice-old");
        handler.handleTextMessage(aliceOld, join("alice", ALICE_KEY));
        for (int i = 1; i < RoomRegistry.MAX_PEERS_PER_ROOM; i++) {
            handler.handleTextMessage(new FakeWebSocketSession("s" + i), join("p" + i, "k" + i));
        }
        assertEquals(RoomRegistry.MAX_PEERS_PER_ROOM, registry.peersInRoom(ROOM).size());

        FakeWebSocketSession aliceNew = new FakeWebSocketSession("alice-new");
        handler.handleTextMessage(aliceNew, join("alice", ALICE_KEY));

        assertEquals(SignalType.PEER_LIST, lastMessage(aliceNew).getType(),
                "Nguoi cu noi lai khong chiem them cho, khong duoc bao phong day");
        assertEquals(RoomRegistry.MAX_PEERS_PER_ROOM, registry.peersInRoom(ROOM).size());
    }

    // ------------------------------------------------------------ helpers

    private TextMessage join(String peerId, String rejoinKey) throws Exception {
        SignalMessage join = SignalMessage.join(ROOM, peerId, "User " + peerId);
        join.setRejoinKey(rejoinKey);
        return new TextMessage(objectMapper.writeValueAsString(join));
    }

    private TextMessage offer(String from, String to) throws Exception {
        SignalMessage offer = new SignalMessage();
        offer.setType(SignalType.OFFER);
        offer.setRoomId(ROOM);
        offer.setFromPeerId(from);
        offer.setToPeerId(to);
        offer.setPayload("{}");
        offer.setRejoinKey(ALICE_KEY); // client loi/co y nhet ma vao OFFER - server phai xoa
        return new TextMessage(objectMapper.writeValueAsString(offer));
    }

    private SignalMessage lastMessage(FakeWebSocketSession session) throws Exception {
        List<WebSocketMessage<?>> sent = session.getSentMessages().stream()
                .filter(TextMessage.class::isInstance)
                .toList();
        assertFalse(sent.isEmpty(), "Server phai tra loi");
        return objectMapper.readValue(((TextMessage) Objects.requireNonNull(sent.get(sent.size() - 1))).getPayload(),
                SignalMessage.class);
    }
}
