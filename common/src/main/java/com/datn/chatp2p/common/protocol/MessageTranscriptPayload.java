package com.datn.chatp2p.common.protocol;

import java.util.List;

/**
 * Payload cua {@code EnvelopeType.MESSAGE_TRANSCRIPT}: 1 phan lich su chat NHOM gui cho peer moi
 * vao phong (conversation backfilling). Lich su dai duoc chia nhieu goi de vua 1 datagram UDP;
 * moi goi duoc xac nhan bang {@code MESSAGE_ACK(batchId)} va gui lai neu mat.
 *
 * <p>Khong bao gio chua tin nhan rieng (DM). Moi nguoi chi gui lai tin do chinh minh viet; ben
 * nhan bo moi tin co {@code authorId} khac nguoi gui goi nay.
 */
public record MessageTranscriptPayload(String batchId, List<HistoryMessage> messages) {

    /** 1 tin trong lich su; {@code authorName} de hien thi ca khi tac gia da roi phong. */
    public record HistoryMessage(String id, String authorId, String authorName, String text, long timeSent) {
    }
}
