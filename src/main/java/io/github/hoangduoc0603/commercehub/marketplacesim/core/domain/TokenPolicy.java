package io.github.hoangduoc0603.commercehub.marketplacesim.core.domain;

import java.time.Duration;

// Thời hạn của một sàn. Lõi không biết số nào của sàn nào; phương ngữ đưa vào (Shopee: 10 phút, 4 giờ, 30 ngày,
// 5 phút; TikTok ở G2 có số khác).
public record TokenPolicy(
        Duration codeTtl,
        Duration accessTokenTtl,
        Duration refreshTokenTtl,
        Duration previousAccessTokenGrace,
        Duration maxAuthorization) {
}
