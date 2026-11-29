package io.github.hoangduoc0603.commercehub.marketplacesim;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.atomic.AtomicReference;

// Đồng hồ của test: bắt đầu ở giờ thật, chỉ tiến khi test gọi advance(). Sim chạy giờ thật (spec G1), đồng hồ này chỉ
// thay Clock trong test để kiểm hạn 10 phút, 4 giờ, 30 ngày mà không chờ thật.
// Mọi test dùng chung một context và một đồng hồ: test chỉ tua tới, không lùi, và luôn ký bằng clock.instant().
public final class MutableClock extends Clock {

    // Có phần lẻ dưới micro giây như Instant.now() trên Linux (runner CI, pod lab); trên macOS Instant.now() chỉ tới micro
    // giây nên lỗi làm tròn timestamptz không lộ ra (CI đỏ lần đầu 2026-11-29, 7 test SIM05). Cố định 999 ns để test
    // trên Mac cũng gặp đúng trường hợp đó.
    private final AtomicReference<Instant> now =
            new AtomicReference<>(Instant.now().truncatedTo(ChronoUnit.MICROS).plusNanos(999));

    public void advance(Duration duration) {
        now.updateAndGet(instant -> instant.plus(duration));
    }

    @Override
    public Instant instant() {
        return now.get();
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        throw new UnsupportedOperationException("sim chỉ dùng UTC");
    }
}
