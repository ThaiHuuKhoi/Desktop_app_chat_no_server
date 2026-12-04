package com.datn.chatp2p.client.view;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PresenceNoticesTest {

    private final PresenceNotices notices = new PresenceNotices();

    @Test
    void quickRejoinAfterReconnectShowsNothing() {
        notices.joined("b", "Bình", 0);
        notices.due(2_000); // "Bình đã vào phòng"
        notices.left("b", "Bình", 10_000);           // ket noi lai: duong P2P cu bi thay
        notices.joined("b", "Bình", 11_500);         // 1,5 s sau da vao lai

        assertTrue(notices.due(30_000).isEmpty(), "Roi roi vao lai ngay thi khong bao gi");
    }

    @Test
    void realLeaveIsShownAfterGracePeriod() {
        notices.left("b", "Bình", 0);

        assertTrue(notices.due(PresenceNotices.LEAVE_GRACE_MILLIS - 1).isEmpty(), "Chua het thoi gian cho");
        assertEquals(List.of(new PresenceNotices.Notice(false, "Bình đã rời phòng")),
                notices.due(PresenceNotices.LEAVE_GRACE_MILLIS));
    }

    @Test
    void joinsCloseTogetherAreMergedIntoOneLine() {
        notices.joined("a", "An", 0);
        notices.joined("b", "Bình", 300);
        notices.joined("c", "Chi", 600);
        notices.joined("d", "Dũng", 900);

        assertTrue(notices.due(1_000).isEmpty(), "Con dang gom");
        assertEquals(List.of(new PresenceNotices.Notice(true, "An, Bình và 2 người khác đã vào phòng")),
                notices.due(900 + PresenceNotices.JOIN_BATCH_MILLIS));
        assertTrue(notices.due(60_000).isEmpty(), "Moi dong chi hien mot lan");
    }

    @Test
    void namesAreJoinedNaturally() {
        assertEquals("An", PresenceNotices.describe(List.of("An")));
        assertEquals("An và Bình", PresenceNotices.describe(List.of("An", "Bình")));
        assertEquals("An, Bình và Chi", PresenceNotices.describe(List.of("An", "Bình", "Chi")));
    }
}
