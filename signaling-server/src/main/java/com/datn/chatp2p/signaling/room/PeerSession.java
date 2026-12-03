package com.datn.chatp2p.signaling.room;

import org.springframework.web.socket.WebSocketSession;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Objects;

/**
 * Mot peer dang ket noi toi signaling server: gan mot {@link WebSocketSession}
 * voi thong tin phong / danh tinh toi gian (khong luu gi ve noi dung chat).
 *
 * <p>{@code authenticated} / {@code identityKey}: nguoi nay vao bang token tai khoan hop le hay la
 * khach tu dat ten, va khoa danh tinh da dang ky cua tai khoan - gui kem PEER_LIST / PEER_JOINED de
 * nguoi trong phong phan biet tai khoan that voi khach dat trung ten, va tu doi chieu khoa trong
 * {@code PEER_IDENTITY} (Co-che-xac-thuc-danh-tinh.md Buoc 7).
 */
public final class PeerSession {

    private final WebSocketSession webSocketSession;
    private final String roomId;
    private final String peerId;
    private final String userName;
    private final boolean authenticated;
    private final String identityKey;
    /** SHA-256 cua "ma noi lai" client gui trong JOIN; null neu client khong gui (client cu). */
    private final byte[] rejoinKeyHash;

    public PeerSession(WebSocketSession webSocketSession, String roomId, String peerId, String userName) {
        this(webSocketSession, roomId, peerId, userName, false, null);
    }

    public PeerSession(WebSocketSession webSocketSession, String roomId, String peerId, String userName,
                       boolean authenticated, String identityKey) {
        this(webSocketSession, roomId, peerId, userName, authenticated, identityKey, null);
    }

    /** @param rejoinKey "ma noi lai" trong JOIN (xem {@code SignalMessage#getRejoinKey}); chi luu ban bam. */
    public PeerSession(WebSocketSession webSocketSession, String roomId, String peerId, String userName,
                       boolean authenticated, String identityKey, String rejoinKey) {
        this.webSocketSession = Objects.requireNonNull(webSocketSession, "webSocketSession");
        this.roomId = Objects.requireNonNull(roomId, "roomId");
        this.peerId = Objects.requireNonNull(peerId, "peerId");
        this.userName = Objects.requireNonNull(userName, "userName");
        this.authenticated = authenticated;
        this.identityKey = authenticated ? identityKey : null;
        this.rejoinKeyHash = rejoinKey == null || rejoinKey.isBlank() ? null : sha256(rejoinKey);
    }

    /**
     * {@code true} neu {@code newcomer} la CHINH nguoi nay vua ket noi lai: cung phong, cung peerId va mang
     * dung "ma noi lai". Ca 2 ben phai co ma - client cu khong gui ma thi khong bao gio duoc thay.
     * So sanh thoi gian khong doi ({@link MessageDigest#isEqual}) de khong lo dan tung byte qua thoi gian.
     */
    public boolean isSameClientAs(PeerSession newcomer) {
        return rejoinKeyHash != null && newcomer.rejoinKeyHash != null
                && roomId.equals(newcomer.roomId) && peerId.equals(newcomer.peerId)
                && MessageDigest.isEqual(rejoinKeyHash, newcomer.rejoinKeyHash);
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JVM khong co SHA-256", e);
        }
    }

    public WebSocketSession getWebSocketSession() {
        return webSocketSession;
    }

    public String getRoomId() {
        return roomId;
    }

    public String getPeerId() {
        return peerId;
    }

    public String getUserName() {
        return userName;
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    /** Khoa danh tinh (Base64 X.509) da dang ky cua tai khoan; null voi khach hoac tai khoan chua gan khoa. */
    public String getIdentityKey() {
        return identityKey;
    }
}
