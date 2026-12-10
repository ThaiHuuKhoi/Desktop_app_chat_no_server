package com.datn.chatp2p.signaling.turn;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.function.Predicate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestHeader;

import com.datn.chatp2p.signaling.auth.AuthController;
import com.datn.chatp2p.signaling.auth.AuthService;
import com.datn.chatp2p.signaling.limit.RequestRateLimiter;

/**
 * {@code GET /turn-credentials}: chi con cho client 1.0.3 tro ve truoc; client moi nhan tai khoan TURN qua
 * PEER_LIST / PEER_JOINED sau khi vao phong (SignalingWebSocketHandler). Cap cho client DA DANG NHAP (header
 * {@code Authorization: Bearer <token>}). Truoc day ai cung lay duoc tai khoan han 6 gio, nen nguoi la
 * co the dung coturn cua nhom lam relay mien phi va tieu het bang thong VPS. Van gioi han
 * {@value #MAX_REQUESTS_PER_MINUTE} lan/phut moi IP, kiem tra truoc token de khong ai dung endpoint nay
 * do token hang loat.
 */
@RestController
public class TurnController {

    static final int MAX_REQUESTS_PER_MINUTE = 20;
    private static final long WINDOW_MILLIS = 60_000;
    private static final Logger log = LoggerFactory.getLogger(TurnController.class);

    private final TurnCredentialService service;
    private final Predicate<String> validToken;
    // Bao mat: ban cu dung 1 map theo IP khong bao gio xoa khoa - xoay vong dia chi (vd ca dai IPv6)
    // lam phinh bo nho server vinh vien va moi dia chi moi lai co han muc moi. RequestRateLimiter xoa
    // khoa het han, chan tong so khoa va gop IPv6 theo /64.
    private final RequestRateLimiter limiter = new RequestRateLimiter(MAX_REQUESTS_PER_MINUTE, WINDOW_MILLIS);

    @Autowired
    public TurnController(TurnCredentialService service, AuthService auth) {
        this(service, token -> auth.authenticate(token).isPresent());
    }

    TurnController(TurnCredentialService service, Predicate<String> validToken) {
        this.service = service;
        this.validToken = validToken;
    }

    @GetMapping("/turn-credentials")
    public TurnCredentialService.TurnCredentials credentials(HttpServletRequest request,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        String ip = request.getRemoteAddr();
        if (!allow(ip)) {
            log.warn("Tu choi cap TURN cho {}: qua {} lan/phut", ip, MAX_REQUESTS_PER_MINUTE);
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Quá nhiều yêu cầu, thử lại sau");
        }
        if (!authorized(authorization)) {
            log.info("Tu choi cap TURN cho {}: chua dang nhap hoac token het han", ip);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập không hợp lệ");
        }
        return service.issue().orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Server không cấu hình TURN"));
    }

    boolean authorized(String authorization) {
        String token = AuthController.bearer(authorization);
        return !token.isBlank() && validToken.test(token);
    }

    boolean allow(String ip) {
        return limiter.tryAcquire(RequestRateLimiter.networkKey(ip));
    }

    /** So khoa IP dang duoc theo doi (cho test). */
    int trackedKeys() {
        return limiter.trackedKeys();
    }

    /** Xoa khoa het han ngay (cho test). */
    void evictIdle() {
        limiter.evictIdle();
    }
}
