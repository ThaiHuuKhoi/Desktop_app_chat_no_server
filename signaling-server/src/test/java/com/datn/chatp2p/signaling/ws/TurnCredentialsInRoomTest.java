package com.datn.chatp2p.signaling.ws;

import com.datn.chatp2p.common.signal.SignalMessage;
import com.datn.chatp2p.common.signal.SignalType;
import com.datn.chatp2p.signaling.room.RoomRegistry;
import com.datn.chatp2p.signaling.turn.TurnCredentialService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tai khoan TURN chi cap cho nguoi DA VAO PHONG (ke ca khach), gui kem PEER_LIST / PEER_JOINED, thay cho
 * {@code GET /turn-credentials} ma truoc day ai cung goi duoc.
 */
class TurnCredentialsInRoomTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private SignalingWebSocketHandler handler(TurnCredentialService turn) {
        SignalingWebSocketHandler handler = new SignalingWebSocketHandler(new RoomRegistry(), objectMapper, null, false,
                SignalingWebSocketHandler.MAX_CONNECTIONS_PER_ADDRESS);
        handler.setTurnCredentialService(turn);
        return handler;
    }

    @Test
    void newcomerGetsTurnInPeerListAndEveryoneInsideGetsAFreshOneInPeerJoined() throws Exception {
        SignalingWebSocketHandler handler = handler(new TurnCredentialService("bi-mat", "turn.example", 3478, 1800));
        FakeWebSocketSession first = new FakeWebSocketSession("a");
        handler.handleTextMessage(first, join("phong", "pa"));
        SignalMessage.TurnCredentials firstOwn = only(decode(first.getSentMessages()), SignalType.PEER_LIST).getTurn();
        assertNotNull(firstOwn, "Khach vao phong cung duoc cap TURN");
        assertEquals("turn.example", firstOwn.getHost());
        assertEquals(3478, firstOwn.getPort());
        assertEquals(1800, firstOwn.getTtlSeconds());
        first.getSentMessages().clear();

        FakeWebSocketSession second = new FakeWebSocketSession("b");
        handler.handleTextMessage(second, join("phong", "pb"));

        assertNotNull(only(decode(second.getSentMessages()), SignalType.PEER_LIST).getTurn());
        SignalMessage.TurnCredentials renewed = only(decode(first.getSentMessages()), SignalType.PEER_JOINED).getTurn();
        assertNotNull(renewed, "Nguoi da o trong phong nhan tai khoan moi khi co nguoi vao");
        assertNotNull(renewed.getPassword());
    }

    @Test
    void noTurnFieldWhenServerHasNoTurnConfigured() throws Exception {
        SignalingWebSocketHandler handler = handler(new TurnCredentialService("", "", 3478, 1800));
        FakeWebSocketSession session = new FakeWebSocketSession("a");
        handler.handleTextMessage(session, join("phong", "pa"));
        assertNull(only(decode(session.getSentMessages()), SignalType.PEER_LIST).getTurn());
    }

    @Test
    void legacyClientWithoutProtocolVersionGetsNoNewField() throws Exception {
        SignalingWebSocketHandler handler = handler(new TurnCredentialService("bi-mat", "turn.example", 3478, 1800));
        FakeWebSocketSession session = new FakeWebSocketSession("a");
        handler.handleTextMessage(session, new TextMessage(
                "{\"type\":\"JOIN\",\"roomId\":\"phong\",\"fromPeerId\":\"pa\",\"userName\":\"cu\"}"));
        String raw = ((TextMessage) session.getSentMessages().get(0)).getPayload();
        assertEquals(-1, raw.indexOf("\"turn\""), "Client rat cu gap truong la se loi parse ca ban tin");
    }

    @Test
    void issuingIsCappedPerAddress() {
        SignalingWebSocketHandler handler = handler(new TurnCredentialService("bi-mat", "turn.example", 3478, 1800));
        FakeWebSocketSession session = new FakeWebSocketSession("s");
        session.getAttributes().put("accountInfo", Boolean.TRUE);   // nhu sau 1 JOIN cua client moi
        int issued = 0;
        for (int i = 0; i < SignalingWebSocketHandler.TURN_ISSUES_PER_MINUTE + 5; i++) {
            if (handler.turnFor(session) != null) {
                issued++;
            }
        }
        assertEquals(SignalingWebSocketHandler.TURN_ISSUES_PER_MINUTE, issued);
    }

    private TextMessage join(String roomId, String peerId) throws Exception {
        return new TextMessage(objectMapper.writeValueAsString(SignalMessage.join(roomId, peerId, "khach-" + peerId)));
    }

    private List<SignalMessage> decode(List<WebSocketMessage<?>> messages) throws Exception {
        List<SignalMessage> result = new ArrayList<>();
        for (WebSocketMessage<?> m : messages) {
            result.add(objectMapper.readValue(((TextMessage) m).getPayload(), SignalMessage.class));
        }
        return result;
    }

    private static SignalMessage only(List<SignalMessage> messages, SignalType type) {
        List<SignalMessage> matching = messages.stream().filter(m -> m.getType() == type).toList();
        assertEquals(1, matching.size(), "Can dung 1 ban tin " + type + ", co " + matching);
        return matching.get(0);
    }
}
