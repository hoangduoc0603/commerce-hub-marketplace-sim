package io.github.hoangduoc0603.commercehub.marketplacesim.core.application;

import java.time.Clock;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.port.out.SimSettingRepository;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.SimSetting;

// Lớp ghi đè của cấu hình giả định (SIM-02). Đọc DB mỗi lần cần, không cache: một khóa chính, bảng vài dòng, và ghi
// đè có hiệu lực ngay ở request kế tiếp kể cả khi sau này chạy nhiều replica.
@Service
public class SettingService {

    private final SimSettingRepository settings;
    private final Clock clock;

    public SettingService(SimSettingRepository settings, Clock clock) {
        this.settings = settings;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Optional<String> override(String key) {
        return settings.findById(key).map(SimSetting::value);
    }

    @Transactional
    public void put(String key, String value) {
        settings.findById(key).ifPresentOrElse(
                setting -> setting.change(value, clock.instant()),
                () -> settings.insert(new SimSetting(key, value, clock.instant())));
    }

    @Transactional
    public void reset(String key) {
        settings.deleteById(key);
    }
}
