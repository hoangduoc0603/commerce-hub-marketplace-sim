package io.github.hoangduoc0603.commercehub.marketplacesim.core.adapter.in.admin;

import org.apache.catalina.connector.Connector;

// Cổng riêng của admin API (AdminPortConfiguration). Giữ chính Connector đã thêm vào Tomcat, để biết cổng thật khi cấu hình là 0 (test).
public final class AdminPort {

    private final int configuredPort;
    private final Connector connector;

    AdminPort(int configuredPort) {
        this.configuredPort = configuredPort;
        this.connector = new Connector();
        this.connector.setPort(configuredPort);
    }

    Connector connector() {
        return connector;
    }

    // Cổng đang nghe; trước khi Tomcat khởi động (hoặc không có web server) là cổng cấu hình.
    public int localPort() {
        int local = connector.getLocalPort();
        return local > 0 ? local : configuredPort;
    }
}
