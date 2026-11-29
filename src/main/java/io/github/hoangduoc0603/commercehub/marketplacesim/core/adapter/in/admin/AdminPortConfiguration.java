package io.github.hoangduoc0603.commercehub.marketplacesim.core.adapter.in.admin;

import java.io.IOException;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// Admin API nghe trên cổng riêng (spec G1: "Admin API trên port riêng, không ra ngoài qua edge"). Route của edge
// (ticket 15) chỉ trỏ tới cổng 8080, nên admin không bao giờ ra ngoài cụm.
//
// Cách làm: thêm một Connector Tomcat thứ hai trong cùng web server, và một interceptor tách theo cổng nhận request:
// handler của admin (@AdminApi) chỉ chạy trên cổng admin, mọi handler khác chỉ trên cổng chính.
// Quyết định theo HANDLER mà Spring MVC đã chọn, không theo chuỗi URI: bản đầu so getRequestURI() với "/admin/" và bị
// vượt bằng "/%61dmin/apps" hay "/admin;x/apps" (URI thô khác, nhưng Spring giải mã và bỏ path parameter rồi vẫn khớp
// AdminController). Test: AdminPortTests.
// Phương án loại:
// - Actuator endpoint trên management port: Boot 4 bỏ @RestControllerEndpoint, endpoint tùy biến chỉ có
//   read/write/delete operation, không hợp với REST tạo App/Shop có body và mã 201/409.
// - Một ApplicationContext con có web server riêng: nặng hơn nhiều cho cùng kết quả.
// Admin không xác thực: chỉ trong cụm; NetworkPolicy chặn pod lạ hoãn tới G7 (spec G0 "Sửa phạm vi").
@Configuration(proxyBeanMethods = false)
class AdminPortConfiguration implements WebMvcConfigurer {

    private final AdminPort adminPort;

    AdminPortConfiguration(@Value("${sim.admin.port}") int port) {
        this.adminPort = new AdminPort(port);
    }

    @Bean
    AdminPort adminPort() {
        return adminPort;
    }

    @Bean
    WebServerFactoryCustomizer<TomcatServletWebServerFactory> adminConnector() {
        return factory -> factory.addAdditionalConnectors(adminPort.connector());
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // Chạy trước mọi interceptor khác (ShopeeApiInterceptor kiểm chữ ký): sai cổng thì 404, không lộ gì thêm.
        registry.addInterceptor(new PortSeparation(adminPort)).order(Ordered.HIGHEST_PRECEDENCE);
    }

    private record PortSeparation(AdminPort adminPort) implements HandlerInterceptor {

        @Override
        public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
                throws IOException {
            // Lượt ERROR là trang lỗi của chính request đã bị chặn ở đây (sendError bên dưới): để nó chạy.
            if (request.getDispatcherType() == DispatcherType.ERROR) {
                return true;
            }
            boolean onAdminPort = request.getLocalPort() == adminPort.localPort();
            boolean adminHandler = handler instanceof HandlerMethod method
                    && method.getBeanType().isAnnotationPresent(AdminApi.class);
            if (onAdminPort != adminHandler) {
                // 404 như đường dẫn không tồn tại: không để lộ là có admin API ở cổng khác.
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return false;
            }
            return true;
        }
    }
}
