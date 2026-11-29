package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

// Chữ ký request của Shopee Open API v2 (SIM-06). Nguồn: https://open.shopee.com/developer-guide/16 mục "Signature
// calculation" (Last Updated 2025-11-21, tra 2026-11-29):
//   Shop API:   partner_id + api path + timestamp + access_token + shop_id
//   Public API: partner_id + api path + timestamp
//   sign = hex thường của HMAC-SHA256(partner_key, base string). Không ký query khác, không ký body.
// Merchant API (merchant_id) chỉ cho nhà bán xuyên biên giới, không thuộc phạm vi sim.
public final class ShopeeSigner {

    private static final String ALGORITHM = "HmacSHA256";

    private ShopeeSigner() {
    }

    public static String publicBaseString(long partnerId, String path, long timestamp) {
        return partnerId + path + timestamp;
    }

    public static String shopBaseString(long partnerId, String path, long timestamp, String accessToken, long shopId) {
        return partnerId + path + timestamp + accessToken + shopId;
    }

    public static String sign(String partnerKey, String baseString) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            // Khóa là chuỗi partner key mã hóa UTF-8, không decode hex (như mọi demo trong tài liệu: partner_key.encode()).
            mac.init(new SecretKeySpec(partnerKey.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(baseString.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            // HmacSHA256 bắt buộc có trên mọi JDK; khóa rỗng là lỗi dữ liệu của sim, không phải của request.
            throw new IllegalStateException("cannot compute HMAC-SHA256", e);
        }
    }

    // So sánh thời gian hằng (MessageDigest.isEqual) để thời gian phản hồi không lộ số ký tự đầu đúng.
    // Chỉ nhận đúng hex thường: tài liệu ghi "hexadecimal all-lowercase hash value".
    public static boolean matches(String partnerKey, String baseString, String providedSign) {
        byte[] expected = sign(partnerKey, baseString).getBytes(StandardCharsets.US_ASCII);
        byte[] provided = providedSign.getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(expected, provided);
    }
}
