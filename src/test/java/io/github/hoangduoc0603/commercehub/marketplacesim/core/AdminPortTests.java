package io.github.hoangduoc0603.commercehub.marketplacesim.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.hoangduoc0603.commercehub.marketplacesim.SimTestSupport;

// SIM-02 (admin API là lớp ghi đè cấu hình) và story 102. Admin API chỉ ở cổng admin (spec G1: không ra ngoài qua edge, vì edge chỉ trỏ cổng chính); API Shopee chỉ ở cổng chính.
class AdminPortTests extends SimTestSupport {

    @ParameterizedTest
    @ValueSource(strings = {"/admin/apps", "/%61dmin/apps", "/admin;x/apps", "/./admin/apps", "/api/../admin/apps"})
    void SIM02_adminApiIsNotReachableOnThePublicPort(String path) {
        Response response = postJson(apiBase + path, Map.of("name", "x"));

        assertThat(response.status()).as(path + " " + response.body()).isNotEqualTo(201);
        assertThat(adminBase).isNotEqualTo(apiBase);
    }

    @Test
    void SIM02_shopeeApiAndAuthPageAreNotReachableOnTheAdminPort() {
        assertThat(get(adminBase + "/auth?partner_id=1").status()).isEqualTo(404);
        assertThat(postJson(adminBase + TOKEN_GET, Map.of()).status()).isEqualTo(404);
    }
}
