package com.datn.chatp2p.client.session;

import com.datn.chatp2p.common.protocol.MessageTranscriptPayload.HistoryMessage;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Lich su chat NHOM cua phien (khong gom tin nhan rieng), dung de gui cho peer moi vao phong
 * (conversation backfilling, Tai-lieu-ky-thuat.md muc E.4 buoc 6). Chi nam trong RAM, mat khi
 * roi phong - dung tinh than ephemeral. Thread-safe.
 */
final class GroupHistory {

    /** Giu toi da bay nhieu tin gan nhat. */
    static final int MAX_MESSAGES = 200;
    /** Tong so ky tu (text + ten) toi da trong 1 goi MESSAGE_TRANSCRIPT. */
    static final int BATCH_CHAR_BUDGET = 6_000;
    /**
     * Tin dai hon gioi han nay khong dua vao lich su: 12 000 ky tu UTF-8 (toi da 3 byte) + Base64
     * cua Envelope van duoi gioi han 65 507 byte cua 1 datagram.
     */
    static final int MAX_TEXT_CHARS = 12_000;

    private final List<HistoryMessage> messages = new ArrayList<>();
    private final Set<String> ids = new HashSet<>();
    /** Id cac tin do nguoi khac gui ho (tac gia da roi phong), chua xac minh duoc nguoi viet. */
    private final Set<String> forwarded = new HashSet<>();

    /** @return {@code true} neu la tin moi (chua co id nay) va da duoc them. */
    synchronized boolean add(HistoryMessage message) {
        if (!isAcceptable(message) || !ids.add(message.id())) {
            return false;
        }
        int index = messages.size();
        while (index > 0 && messages.get(index - 1).timeSent() > message.timeSent()) {
            index--; // giu thu tu theo thoi gian (lich su cua nguoi khac co the xen giua)
        }
        messages.add(index, message);
        while (messages.size() > MAX_MESSAGES) {
            String dropped = messages.remove(0).id();
            ids.remove(dropped);
            forwarded.remove(dropped);
        }
        return true;
    }

    /** Them tin do nguoi khac gui ho, danh dau chua xac minh. */
    synchronized boolean addForwarded(HistoryMessage message) {
        if (!add(message)) {
            return false;
        }
        forwarded.add(message.id());
        return true;
    }

    /**
     * Tac gia tu gui tin ma minh dang giu ban gui ho: thay bang ban cua tac gia va bo dau chua xac minh.
     * Chi khi cung id va cung tac gia.
     *
     * @return {@code true} neu da thay.
     */
    synchronized boolean confirmByAuthor(HistoryMessage message) {
        if (!isAcceptable(message) || !forwarded.contains(message.id())) {
            return false;
        }
        for (int i = 0; i < messages.size(); i++) {
            HistoryMessage old = messages.get(i);
            if (old.id().equals(message.id()) && old.authorId().equals(message.authorId())) {
                messages.set(i, new HistoryMessage(old.id(), old.authorId(), message.authorName(),
                        message.text(), old.timeSent()));
                forwarded.remove(message.id());
                return true;
            }
        }
        return false;
    }

    synchronized boolean isForwarded(String id) {
        return forwarded.contains(id);
    }

    /**
     * Tac gia sua tin: thay noi dung. Chi khi {@code authorId} dung la tac gia trong lich su.
     *
     * @return {@code true} neu da sua.
     */
    synchronized boolean edit(String id, String authorId, String newText) {
        for (int i = 0; i < messages.size(); i++) {
            HistoryMessage old = messages.get(i);
            if (old.id().equals(id) && old.authorId().equals(authorId)) {
                HistoryMessage updated = new HistoryMessage(id, authorId, old.authorName(), newText, old.timeSent());
                if (!isAcceptable(updated)) {
                    return false;
                }
                messages.set(i, updated);
                return true;
            }
        }
        return false;
    }

    /**
     * Tac gia xoa tin: bo khoi lich su nhung GIU id trong {@link #ids}, de ban cu nam trong lich su
     * cua nguoi khac khong duoc them lai.
     */
    synchronized boolean remove(String id, String authorId) {
        return messages.removeIf(message -> message.id().equals(id) && message.authorId().equals(authorId));
    }

    synchronized boolean contains(String id) {
        return ids.contains(id);
    }

    synchronized List<HistoryMessage> snapshot() {
        return List.copyOf(messages);
    }

    static boolean isAcceptable(HistoryMessage message) {
        return message != null && message.id() != null && !message.id().isBlank()
                && message.authorId() != null && message.text() != null
                && message.text().length() <= MAX_TEXT_CHARS;
    }

    /**
     * Chon tin gui cho {@code recipientId}: tin cua chinh minh, va tin cua nguoi khong con trong phong
     * (gui ho, ben nhan se danh dau chua xac minh). Tin cua nguoi dang trong phong thi de chinh ho gui;
     * tin cua nguoi nhan thi khong gui lai.
     */
    static List<HistoryMessage> toShare(List<HistoryMessage> history, String selfId, String recipientId,
                                        Predicate<String> inRoom) {
        return history.stream()
                .filter(m -> !m.authorId().equals(recipientId))
                .filter(m -> m.authorId().equals(selfId) || !inRoom.test(m.authorId()))
                .toList();
    }

    /** Cach ben nhan xu ly 1 tin lich su. */
    enum Origin { FROM_AUTHOR, FORWARDED, REJECTED }

    /**
     * Tin do chinh nguoi gui viet thi tin duoc, vi kenh P2P da xac thuc nguoi gui. Tin gui ho chi nhan
     * khi tac gia khong con trong phong va khong phai chinh minh; khong ai gan duoc tin cho minh hay
     * cho nguoi dang co mat, vi nguoi do tu gui tin cua ho.
     */
    static Origin classify(HistoryMessage message, String senderPeerId, String selfId, Predicate<String> inRoom) {
        if (!isAcceptable(message)) {
            return Origin.REJECTED;
        }
        if (message.authorId().equals(senderPeerId)) {
            return Origin.FROM_AUTHOR;
        }
        if (message.authorId().equals(selfId) || inRoom.test(message.authorId())) {
            return Origin.REJECTED;
        }
        return Origin.FORWARDED;
    }

    /** Chia lich su thanh cac goi vua 1 datagram; tin dai co the nam 1 minh 1 goi. */
    static List<List<HistoryMessage>> batches(List<HistoryMessage> history) {
        List<List<HistoryMessage>> result = new ArrayList<>();
        List<HistoryMessage> current = new ArrayList<>();
        int chars = 0;
        for (HistoryMessage message : history) {
            int size = message.text().length() + (message.authorName() == null ? 0 : message.authorName().length());
            if (!current.isEmpty() && chars + size > BATCH_CHAR_BUDGET) {
                result.add(current);
                current = new ArrayList<>();
                chars = 0;
            }
            current.add(message);
            chars += size;
        }
        if (!current.isEmpty()) {
            result.add(current);
        }
        return result;
    }
}
