package com.datn.chatp2p.p2p.signaling;

import com.datn.chatp2p.common.signal.SignalMessage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * JOIN phai mang "ma noi lai" GIONG NHAU o lan dau va moi lan tu ket noi lai (de server nhan ra dung minh),
 * va moi lan vao phong (doi tuong client moi) phai co ma rieng, khong doan duoc.
 */
class WebSocketSignalingClientRejoinKeyTest {

    @Test
    void everyJoinOfOneClientCarriesTheSameRejoinKey() {
        WebSocketSignalingClient client = new WebSocketSignalingClient();

        SignalMessage firstJoin = client.buildJoin();
        SignalMessage joinAfterReconnect = client.buildJoin();

        assertNotNull(firstJoin.getRejoinKey());
        assertFalse(firstJoin.getRejoinKey().isBlank());
        assertEquals(firstJoin.getRejoinKey(), joinAfterReconnect.getRejoinKey());
    }

    @Test
    void eachClientGetsItsOwnUnguessableRejoinKey() {
        String a = new WebSocketSignalingClient().buildJoin().getRejoinKey();
        String b = new WebSocketSignalingClient().buildJoin().getRejoinKey();

        assertNotEquals(a, b);
        assertEquals(43, a.length(), "32 byte ngau nhien, Base64 URL khong dem = 43 ky tu");
    }
}
