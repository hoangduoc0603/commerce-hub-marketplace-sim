package io.github.hoangduoc0603.commercehub.marketplacesim.core.domain;

import java.security.SecureRandom;
import java.util.HexFormat;

// Chuỗi ngẫu nhiên dạng hex thường. Mọi ví dụ trong tài liệu Shopee có code, access_token, refresh_token, request_id
// là 32 ký tự hex (16 byte) và partner key 64 ký tự hex (32 byte), nên sim sinh đúng độ dài đó.
public final class RandomTokens {

    private static final SecureRandom RANDOM = new SecureRandom();

    private RandomTokens() {
    }

    public static String hex(int bytes) {
        byte[] buffer = new byte[bytes];
        RANDOM.nextBytes(buffer);
        return HexFormat.of().formatHex(buffer);
    }

    public static String token() {
        return hex(16);
    }
}
