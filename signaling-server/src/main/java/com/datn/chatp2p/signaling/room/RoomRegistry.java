package com.datn.chatp2p.signaling.room;

import com.datn.chatp2p.common.signal.JoinRejectReason;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;

/**
 * So sach cac phong va cac peer dang co mat trong tung phong, giu hoan toan
 * trong bo nho (khong ben vung - phu hop voi nguyen tac ephemeral cua de
 * cuong: khong luu du lieu tren server trung gian).
 *
 * <p>Chi luu metadata ket noi toi gian (roomId, peerId, userName) - khong bao
 * gio cham vao noi dung tin nhan/SDP, chi lam nhiem vu relay.
 */
@Component
public class RoomRegistry {

    public static final int MAX_PEERS_PER_ROOM = 8;
    /**
     * Tran tong so phong dang mo. Truoc day chi gioi han so nguoi MOI phong - 1 tai khoan mo nhieu
     * ket noi, moi ket noi 1 phong khac ten, lam so phong (va bo nho, thoi gian quet) tang khong gioi han.
     */
    public static final int MAX_ROOMS = 5_000;
    /** Ky tu ngan cach ten phong va "the" mat khau trong roomId cua phong co mat khau (khop RoomConfig o client). */
    static final char PRIVATE_ROOM_SEPARATOR = '~';
    private final Map<String, Map<String, PeerSession>> roomsByRoomId = new ConcurrentHashMap<>();
    /** Chi muc sessionId -> peer: leaveBySession() O(1) thay vi quet moi phong moi lan dong ket noi. */
    private final Map<String, PeerSession> peersBySessionId = new ConcurrentHashMap<>();
    private final Object privateRoomLock = new Object();

    /**
     * Them mot peer vao phong, tao phong neu chua ton tai. Tra ve danh sach cac
     * peer da co san.
     *
     * <p><b>Phai synchronized tren {@code room}:</b> neu khong, 2 peer JOIN gan
     * nhu cung luc (2 thread Tomcat khac nhau xu ly 2 WebSocket session khac
     * nhau) co the CUNG doc duoc {@code existingPeers} rong truoc khi ca 2 kip
     * them minh vao map - ket qua ca 2 ben deu nghi minh la nguoi dau tien,
     * khong ai chu dong gui OFFER, ket noi P2P treo vinh vien. Loi nay co that,
     * phat hien qua {@code RoomSessionRealSignalingServerTest} (module p2p-core)
     * khi 2 RoomSession that join gan nhu dong thoi qua 1 signaling-server that.
     */
    public List<PeerSession> join(PeerSession newPeer) {
        JoinResult result = tryJoin(newPeer);
        if (!result.accepted()) {
            throw new IllegalStateException("Khong vao duoc phong: " + result.rejectReason());
        }
        return result.existingPeers();
    }

    /**
     * Thu them peer vao phong. Tu choi (kem ma ly do {@link JoinRejectReason}) khi phong day, trung
     * peerId, hoac - voi phong co mat khau "ten~the" - dang co phong CUNG TEN nhung KHAC the (sai
     * mat khau, Tai-lieu-ky-thuat.md muc J.2). Server von biet cac the dang dung nen khong lo them gi.
     *
     * <p>Phong co mat khau kiem tra + tao phong duoi {@link #privateRoomLock}: neu khong, 2 nguoi
     * cung luc tao "X~T1" va "X~T2" deu thay chua co phong ten X va ca 2 deu duoc tao.
     */
    public JoinResult tryJoin(PeerSession newPeer) {
        String roomId = newPeer.getRoomId();
        int separator = roomId.indexOf(PRIVATE_ROOM_SEPARATOR);
        if (separator < 0) {
            return joinRoom(newPeer);
        }
        String namePrefix = roomId.substring(0, separator + 1);
        synchronized (privateRoomLock) {
            for (Map.Entry<String, Map<String, PeerSession>> entry : roomsByRoomId.entrySet()) {
                if (entry.getKey().startsWith(namePrefix) && !entry.getKey().equals(roomId)
                        && !entry.getValue().isEmpty()) {
                    return JoinResult.rejected(JoinRejectReason.WRONG_PASSWORD);
                }
            }
            return joinRoom(newPeer);
        }
    }

    private JoinResult joinRoom(PeerSession newPeer) {
        if (!roomsByRoomId.containsKey(newPeer.getRoomId()) && roomsByRoomId.size() >= MAX_ROOMS) {
            return JoinResult.rejected(JoinRejectReason.SERVER_BUSY);
        }
        Map<String, PeerSession> room =
                roomsByRoomId.computeIfAbsent(newPeer.getRoomId(), roomId -> new ConcurrentHashMap<>());
        synchronized (room) {
            PeerSession existing = room.get(newPeer.getPeerId());
            if (existing != null && existing.isSameClientAs(newPeer)) {
                // Chinh nguoi nay vua ket noi lai (rot mang vai giay) truoc khi server kip phat hien ket noi cu
                // da chet: thay cho cu bang ket noi moi, so nguoi trong phong khong doi. Ket noi cu bo khoi chi
                // muc theo session, nen luc no dong han se khong bao PEER_LEFT nham.
                room.put(newPeer.getPeerId(), newPeer);
                peersBySessionId.remove(existing.getWebSocketSession().getId(), existing);
                peersBySessionId.put(newPeer.getWebSocketSession().getId(), newPeer);
                List<PeerSession> others = room.values().stream()
                        .filter(peer -> peer != newPeer)
                        .toList();
                return JoinResult.replaced(others, existing);
            }
            String reject = existing != null ? JoinRejectReason.DUPLICATE_PEER
                    : room.size() >= MAX_PEERS_PER_ROOM ? JoinRejectReason.ROOM_FULL
                    : null;
            if (reject != null) {
                if (room.isEmpty()) {
                    roomsByRoomId.remove(newPeer.getRoomId(), room);
                }
                return JoinResult.rejected(reject);
            }
            List<PeerSession> existingPeers = List.copyOf(room.values());
            room.put(newPeer.getPeerId(), newPeer);
            peersBySessionId.put(newPeer.getWebSocketSession().getId(), newPeer);
            return JoinResult.accepted(existingPeers);
        }
    }

    /**
     * Ket qua {@link #tryJoin}: hoac vao duoc (kem danh sach peer co san), hoac bi tu choi kem ly do.
     * {@code replacedSession} khac null khi day la nguoi cu ket noi lai va da thay cho session cu do -
     * lop goi phai dong session cu va KHONG bao PEER_JOINED (voi ca phong, nguoi nay chua he roi di).
     */
    public record JoinResult(List<PeerSession> existingPeers, String rejectReason, PeerSession replacedSession) {
        static JoinResult accepted(List<PeerSession> existingPeers) {
            return new JoinResult(existingPeers, null, null);
        }

        static JoinResult replaced(List<PeerSession> existingPeers, PeerSession replacedSession) {
            return new JoinResult(existingPeers, null, replacedSession);
        }

        static JoinResult rejected(String reason) {
            return new JoinResult(List.of(), reason, null);
        }

        public boolean accepted() {
            return rejectReason == null;
        }
    }

    /** Xoa mot peer khoi phong (khi roi phong hoac mat ket noi). Tra ve peer vua bi xoa, neu co. */
    public Optional<PeerSession> leave(String roomId, String peerId) {
        Map<String, PeerSession> room = roomsByRoomId.get(roomId);
        if (room == null) {
            return Optional.empty();
        }
        // Dong bo tren cung 1 doi tuong "room" nhu join() - tranh 1 peer dang
        // roi phong giua luc peer khac dang doc existingPeers de join.
        synchronized (room) {
            PeerSession removed = room.remove(peerId);
            if (room.isEmpty()) {
                roomsByRoomId.remove(roomId, room);
            }
            if (removed != null) {
                peersBySessionId.remove(removed.getWebSocketSession().getId(), removed);
            }
            return Optional.ofNullable(removed);
        }
    }

    public Collection<PeerSession> peersInRoom(String roomId) {
        Map<String, PeerSession> room = roomsByRoomId.get(roomId);
        return room == null ? List.of() : List.copyOf(room.values());
    }

    public Optional<PeerSession> find(String roomId, String peerId) {
        Map<String, PeerSession> room = roomsByRoomId.get(roomId);
        return room == null ? Optional.empty() : Optional.ofNullable(room.get(peerId));
    }

    /**
     * Danh sach phong dang co nguoi cho man hinh sanh. Phong co mat khau co roomId "ten~the" (the suy
     * ra tu mat khau o client): van liet ke (de nguoi dung chon roi nhap mat khau) nhung CAT BO the -
     * chi tra ve ten + {@code passwordProtected = true}, khong lo gi de do mat khau.
     */
    public List<RoomSnapshot> activeRooms() {
        List<RoomSnapshot> result = new ArrayList<>();
        roomsByRoomId.forEach((roomId, peers) -> {
            if (!peers.isEmpty()) {
                PeerSession owner = peers.values().iterator().next();
                int separator = roomId.indexOf(PRIVATE_ROOM_SEPARATOR);
                boolean passwordProtected = separator >= 0;
                String displayName = passwordProtected ? roomId.substring(0, separator) : roomId;
                result.add(new RoomSnapshot(displayName, peers.size(), owner.getUserName(), passwordProtected));
            }
        });
        return result;
    }

    /** @param roomId ten phong de hien thi (da cat "the" mat khau neu co). */
    public record RoomSnapshot(String roomId, int peerCount, String ownerUserName, boolean passwordProtected) {
    }

    /** Tim va xoa peer gan voi mot WebSocketSession bi dong (tra chi muc theo sessionId). */
    public Optional<PeerSession> leaveBySession(WebSocketSession session) {
        PeerSession peer = peersBySessionId.get(session.getId());
        return peer == null ? Optional.empty() : leave(peer.getRoomId(), peer.getPeerId());
    }

    /** {@code true} neu {@code session} dang thuc su la peer {@code peerId} trong phong {@code roomId}. */
    public boolean isMember(WebSocketSession session, String roomId, String peerId) {
        PeerSession peer = peersBySessionId.get(session.getId());
        return peer != null && peer.getRoomId().equals(roomId) && peer.getPeerId().equals(peerId);
    }
}
