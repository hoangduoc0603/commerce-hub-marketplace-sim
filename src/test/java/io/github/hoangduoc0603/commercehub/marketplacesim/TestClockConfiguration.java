package io.github.hoangduoc0603.commercehub.marketplacesim;

import java.time.Clock;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

// @Primary thay vì ghi đè bean: Boot tắt bean overriding mặc định, và hai bean khác tên cùng kiểu với một @Primary
// không cần bật nó.
@TestConfiguration(proxyBeanMethods = false)
public class TestClockConfiguration {

    @Bean
    @Primary
    MutableClock testClock() {
        return new MutableClock();
    }
}
