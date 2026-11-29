package io.github.hoangduoc0603.commercehub.marketplacesim;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Giờ thật, không đồng hồ ảo (spec G1). Bean Clock chỉ để test thay bằng đồng hồ tua được.
@Configuration(proxyBeanMethods = false)
class ClockConfiguration {

    @Bean
    Clock systemClock() {
        return Clock.systemUTC();
    }
}
