package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.adapter.in.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
class ShopeeWebConfiguration implements WebMvcConfigurer {

    private final ShopeeApiInterceptor interceptor;

    ShopeeWebConfiguration(ShopeeApiInterceptor interceptor) {
        this.interceptor = interceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // Chỉ chạy trên handler có @ShopeeApi (interceptor tự lọc); khai đường dẫn để rõ phạm vi.
        registry.addInterceptor(interceptor).addPathPatterns("/api/v2/**");
    }
}
