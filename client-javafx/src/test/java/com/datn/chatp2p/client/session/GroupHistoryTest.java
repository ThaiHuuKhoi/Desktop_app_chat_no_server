package com.datn.chatp2p.client.session;

import com.datn.chatp2p.common.protocol.MessageTranscriptPayload.HistoryMessage;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GroupHistoryTest {

    private static HistoryMessage msg(String id, long time, String text) {
        return new HistoryMessage(id, "author", "Tên", text, time);
    }

    @Test
    void deduplicatesByIdAndKeepsChronologicalOrder() {
        GroupHistory history = new GroupHistory();
        assertTrue(history.add(msg("b", 20, "hai")));
        assertTrue(history.add(msg("a", 10, "một")));
        assertTrue(history.add(msg("c", 30, "ba")));
        assertFalse(history.add(msg("a", 10, "một")), "Cung id (vd 2 nguoi cung gui lich su) chi giu 1");

        assertEquals(List.of("a", "b", "c"), history.snapshot().stream().map(HistoryMessage::id).toList());
    }

    @Test
    void keepsOnlyMostRecentMessages() {
        GroupHistory history = new GroupHistory();
        for (int i = 0; i < GroupHistory.MAX_MESSAGES + 5; i++) {
            history.add(msg("m" + i, i, "x"));
        }
        List<HistoryMessage> snapshot = history.snapshot();
        assertEquals(GroupHistory.MAX_MESSAGES, snapshot.size());
        assertEquals("m5", snapshot.get(0).id());
        assertFalse(history.contains("m0"));
    }

    @Test
    void rejectsInvalidOrOversizedMessages() {
        GroupHistory history = new GroupHistory();
        assertFalse(history.add(new HistoryMessage(null, "a", "n", "x", 1)));
        assertFalse(history.add(new HistoryMessage("id", null, "n", "x", 1)));
        assertFalse(history.add(msg("big", 1, "x".repeat(GroupHistory.MAX_TEXT_CHARS + 1))));
    }

    @Test
    void batchesStayWithinBudget() {
        List<HistoryMessage> messages = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            messages.add(msg("m" + i, i, "y".repeat(500)));
        }
        messages.add(msg("long", 99, "z".repeat(GroupHistory.MAX_TEXT_CHARS)));

        List<List<HistoryMessage>> batches = GroupHistory.batches(messages);
        assertEquals(51, batches.stream().mapToInt(List::size).sum(), "Khong mat tin nao khi chia goi");
        for (List<HistoryMessage> batch : batches) {
            int chars = batch.stream().mapToInt(m -> m.text().length() + m.authorName().length()).sum();
            assertTrue(batch.size() == 1 || chars <= GroupHistory.BATCH_CHAR_BUDGET);
        }
        assertEquals(List.of(), GroupHistory.batches(List.of()));
    }

    @Test
    void sharesOwnMessagesAndForwardsOnlyThoseOfDepartedMembers() {
        List<HistoryMessage> all = List.of(
                new HistoryMessage("1", "an", "An", "cua An", 10),
                new HistoryMessage("2", "binh", "Binh", "cua Binh da roi phong", 20),
                new HistoryMessage("3", "chi", "Chi", "cua Chi con trong phong", 30),
                new HistoryMessage("4", "dung", "Dung", "cua chinh nguoi nhan", 40));
        Set<String> inRoom = Set.of("an", "chi", "dung");

        assertEquals(List.of("1", "2"),
                GroupHistory.toShare(all, "an", "dung", inRoom::contains).stream().map(HistoryMessage::id).toList(),
                "An gui tin cua An va gui ho tin cua Binh; tin cua Chi de Chi tu gui, tin cua Dung khong gui lai");
    }

    @Test
    void classifiesIncomingHistory() {
        Set<String> inRoom = Set.of("an", "chi");
        assertEquals(GroupHistory.Origin.FROM_AUTHOR, GroupHistory.classify(
                new HistoryMessage("1", "an", "An", "hi", 10), "an", "dung", inRoom::contains));
        assertEquals(GroupHistory.Origin.FORWARDED, GroupHistory.classify(
                new HistoryMessage("2", "binh", "Binh", "x", 10), "an", "dung", inRoom::contains),
                "Binh da roi phong: nhan nhung chua xac minh");
        assertEquals(GroupHistory.Origin.REJECTED, GroupHistory.classify(
                new HistoryMessage("3", "chi", "Chi", "gia", 10), "an", "dung", inRoom::contains),
                "Chi dang trong phong: chi Chi duoc gui tin cua Chi");
        assertEquals(GroupHistory.Origin.REJECTED, GroupHistory.classify(
                new HistoryMessage("4", "dung", "Dung", "gia", 10), "an", "dung", inRoom::contains),
                "Khong ai gan duoc tin cho nguoi nhan");
        assertEquals(GroupHistory.Origin.REJECTED, GroupHistory.classify(
                new HistoryMessage("5", null, "?", "x", 10), "an", "dung", inRoom::contains));
    }

    @Test
    void authorCopyReplacesForwardedCopy() {
        GroupHistory history = new GroupHistory();
        assertTrue(history.addForwarded(new HistoryMessage("1", "binh", "Binh", "ban da bi sua", 10)));
        assertTrue(history.isForwarded("1"));
        assertFalse(history.addForwarded(new HistoryMessage("1", "binh", "Binh", "ban khac", 10)),
                "Ban gui ho thu hai cung id bi bo");

        assertFalse(history.confirmByAuthor(new HistoryMessage("1", "an", "An", "gia", 10)),
                "Khac tac gia thi khong thay");
        assertTrue(history.confirmByAuthor(new HistoryMessage("1", "binh", "Binh", "ban goc", 10)));
        assertFalse(history.isForwarded("1"));
        assertEquals("ban goc", history.snapshot().get(0).text());
        assertFalse(history.confirmByAuthor(new HistoryMessage("1", "binh", "Binh", "lan nua", 10)),
                "Da xac minh roi thi khong thay nua");
    }
}
