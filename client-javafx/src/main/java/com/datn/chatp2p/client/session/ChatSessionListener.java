package com.datn.chatp2p.client.session;

import com.datn.chatp2p.common.model.ChatMessage;

/** Su kien tu {@link ChatSession} gui len giao dien. Co the duoc goi tu thread khac JavaFX. */
public interface ChatSessionListener {

    /** 1 peer da ket noi xong VA trao khoa xong - gui/nhan tin duoc ngay. */
    void onPeerJoined(SessionPeer peer);

    /** Called when the peer's long-lived identity key has been verified. */
    default void onPeerIdentityUpdated(SessionPeer peer) {
    }

    void onPeerLeft(String peerId);

    void onMessageReceived(ChatMessage message);

    /** Tin nhan rieng, tach khoi transcript nhom. */
    default void onDirectMessageReceived(String peerId, ChatMessage message) {
    }

    /**
     * Nhan cac tin nhom truoc do cua {@code fromPeerId} do chinh ho gui lai (khi minh moi vao phong).
     * Chi gom cac tin CHUA co (hoac dang giu ban gui ho) va moi tin deu co tac gia la {@code fromPeerId}.
     *
     * @param authorNames ten hien thi theo authorId (ke ca nguoi da roi phong).
     */
    default void onHistoryReceived(String fromPeerId, java.util.List<ChatMessage> messages,
                                   java.util.Map<String, String> authorNames) {
    }

    /**
     * Nhan tin nhom truoc do cua nguoi da roi phong, do {@code fromPeerId} gui ho. KHONG xac minh duoc
     * nguoi viet - giao dien phai danh dau la chua xac minh. Neu sau nay chinh tac gia gui lai tin cung
     * id, tin do den qua {@link #onHistoryReceived} va thay ban gui ho.
     */
    default void onForwardedHistoryReceived(String fromPeerId, java.util.List<ChatMessage> messages,
                                            java.util.Map<String, String> authorNames) {
    }

    /**
     * 1 peer bat dau / ngung go.
     *
     * @param direct {@code true} neu peer dang go trong tab tin nhan rieng voi minh.
     */
    default void onPeerTyping(String peerId, boolean direct, boolean typing) {
    }

    /**
     * 1 lan truyen file thay doi trang thai: loi moi moi ({@code OFFERED}), dang
     * cho tra loi, tien do, hoan tat, bi tu choi / huy / loi.
     */
    default void onFileTransferUpdated(FileTransferStatus status) {
    }

    /**
     * Tin {@code messageId} cua minh vua duoc gui toi {@code recipientPeerIds} (rong neu phong chua
     * co ai). Goi TRUOC moi {@link #onMessageDelivered} cua tin do.
     */
    default void onMessageSent(String messageId, java.util.List<String> recipientPeerIds) {
    }

    /** {@code peerId} da xac nhan nhan tin {@code messageId} (MESSAGE_ACK). */
    default void onMessageDelivered(String messageId, String peerId) {
    }

    /** {@code peerId} da xem tin {@code messageId} cua minh. */
    default void onMessageRead(String messageId, String peerId) {
    }

    /** {@code peerId} them ({@code added}) hoac bo cam xuc {@code emoji} tren tin {@code messageId}. */
    default void onReaction(String messageId, String peerId, String emoji, boolean added) {
    }

    /**
     * {@code peerId} sua ({@code newText} khac null) hoac xoa ({@code newText} null) tin
     * {@code messageId}. Giao dien PHAI kiem tra {@code peerId} dung la tac gia tin goc.
     */
    default void onMessageEdited(String messageId, String peerId, String newText) {
    }

    /** Het luot gui lai ma {@code peerId} van chua xac nhan tin {@code messageId}. */
    default void onMessageDeliveryFailed(String messageId, String peerId) {
    }

    /**
     * Server tu choi cho vao phong (sai mat khau, phong day, token het han...). {@code reason} la ma
     * {@link com.datn.chatp2p.common.signal.JoinRejectReason}; giao dien nen roi phong va bao nguoi dung.
     */
    default void onJoinRejected(String reason) {
    }

    /**
     * Ket noi toi signaling server vua mat ({@code false}, dang tu ket noi lai) hoac vua co lai ({@code true}).
     * Trong luc mat, cac duong P2P da co van chay - chi nguoi moi vao la chua thay minh. Giao dien nen hien
     * trang thai de nguoi dung biet. Co the duoc goi {@code true} ngay lan ket noi dau tien.
     */
    default void onServerConnectionChanged(boolean connected) {
    }

    /** Khong ket noi duoc voi 1 peer; {@code reason} da viet cho nguoi dung doc. */
    void onPeerConnectionFailed(String peerId, String reason);
}
