package com.datn.chatp2p.client.view;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Quyet dinh dong thong bao "vao phong / roi phong" trong khung chat, theo cach cac app chat lon lam:
 * <ul>
 *   <li>Nguoi roi phong roi vao lai trong {@link #LEAVE_GRACE_MILLIS} (thuong la do ket noi lai, may chu
 *       khoi dong lai, hay duong P2P duoc dung lai) thi khong bao gi ca - voi nguoi dung, ho chua he roi di.</li>
 *   <li>Nhieu nguoi vao gan nhu cung luc (trong {@link #JOIN_BATCH_MILLIS}) thi gop thanh mot dong:
 *       "An, Binh va 2 nguoi khac da vao phong".</li>
 * </ul>
 * Khong thread-safe, khong phu thuoc JavaFX: giao dien goi tren luong JavaFX va goi {@link #due} dinh ky.
 */
final class PresenceNotices {

    static final long LEAVE_GRACE_MILLIS = 10_000;
    static final long JOIN_BATCH_MILLIS = 1_500;

    /** Mot dong thong bao can hien: {@code joined} = vao phong, nguoc lai la roi phong. */
    record Notice(boolean joined, String text) {
    }

    private record PendingLeave(String name, long at) {
    }

    private final Map<String, String> pendingJoins = new LinkedHashMap<>();
    private long lastJoinAt;
    private final Map<String, PendingLeave> pendingLeaves = new LinkedHashMap<>();

    void joined(String peerId, String name, long nowMillis) {
        if (pendingLeaves.remove(peerId) != null) {
            return; // vua roi da quay lai: chi la ket noi lai, khong bao
        }
        pendingJoins.put(peerId, name);
        lastJoinAt = nowMillis;
    }

    void left(String peerId, String name, long nowMillis) {
        if (pendingJoins.remove(peerId) != null) {
            return; // vao roi ra ngay trong luc dang gom: khong bao ca hai
        }
        pendingLeaves.put(peerId, new PendingLeave(name, nowMillis));
    }

    /** Cac dong da den luc hien. */
    List<Notice> due(long nowMillis) {
        List<Notice> out = new ArrayList<>();
        if (!pendingJoins.isEmpty() && nowMillis - lastJoinAt >= JOIN_BATCH_MILLIS) {
            out.add(new Notice(true, describe(new ArrayList<>(pendingJoins.values())) + " đã vào phòng"));
            pendingJoins.clear();
        }
        List<String> leftNames = new ArrayList<>();
        pendingLeaves.values().removeIf(leave -> {
            if (nowMillis - leave.at() >= LEAVE_GRACE_MILLIS) {
                leftNames.add(leave.name());
                return true;
            }
            return false;
        });
        if (!leftNames.isEmpty()) {
            out.add(new Notice(false, describe(leftNames) + " đã rời phòng"));
        }
        return out;
    }

    /** "An", "An và Bình", "An, Bình và Chi", "An, Bình và 3 người khác". */
    static String describe(List<String> names) {
        return switch (names.size()) {
            case 0 -> "";
            case 1 -> names.get(0);
            case 2 -> names.get(0) + " và " + names.get(1);
            case 3 -> names.get(0) + ", " + names.get(1) + " và " + names.get(2);
            default -> names.get(0) + ", " + names.get(1) + " và " + (names.size() - 2) + " người khác";
        };
    }
}
