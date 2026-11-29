package io.github.hoangduoc0603.commercehub.marketplacesim;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.web.util.UriComponentsBuilder;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.adapter.in.admin.AdminPort;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeSigner;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// Khung chung của bộ test tuân thủ (spec G1, seam 2): gọi sim bằng HTTP thật trên cổng thật, như adapter của connector
// sẽ gọi. Mọi lớp test con dùng cùng annotation, nên Spring giữ một context và một cặp container cho cả bộ.
// Mỗi test tự tạo App và Shop mới qua admin API, không phụ thuộc dữ liệu test khác để lại.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfiguration.class, TestClockConfiguration.class})
public abstract class SimTestSupport {

    protected static final String TOKEN_GET = "/api/v2/auth/token/get";
    protected static final String TOKEN_REFRESH = "/api/v2/auth/access_token/get";
    protected static final String GET_SHOP_INFO = "/api/v2/shop/get_shop_info";

    protected final JsonMapper json = JsonMapper.builder().build();
    private final HttpClient http = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @LocalServerPort
    private int apiPort;

    @Autowired
    private AdminPort adminPort;

    @Autowired
    protected MutableClock clock;

    protected String apiBase;
    protected String adminBase;

    @BeforeEach
    void bases() {
        apiBase = "http://localhost:" + apiPort;
        adminBase = "http://localhost:" + adminPort.localPort();
    }

    // ---------- HTTP ----------

    public record Response(int status, String body, java.net.http.HttpHeaders headers) {
        public JsonNode json() {
            return JsonMapper.builder().build().readTree(body);
        }

        public String location() {
            return headers.firstValue("Location").orElseThrow();
        }
    }

    protected Response send(HttpRequest request) {
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            return new Response(response.statusCode(), response.body(), response.headers());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    protected Response get(String url) {
        return send(HttpRequest.newBuilder(URI.create(url)).GET().build());
    }

    protected Response postJson(String url, Object body) {
        return send(HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                .build());
    }

    protected Response postForm(String url, Map<String, String> form) {
        String encoded = form.entrySet().stream()
                .map(e -> enc(e.getKey()) + "=" + enc(e.getValue()))
                .collect(Collectors.joining("&"));
        return send(HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(encoded))
                .build());
    }

    protected Response adminPost(String path, Object body) {
        return postJson(adminBase + path, body);
    }

    protected Response adminPut(String path, Object body) {
        return send(HttpRequest.newBuilder(URI.create(adminBase + path))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                .build());
    }

    protected Response adminDelete(String path) {
        return send(HttpRequest.newBuilder(URI.create(adminBase + path)).DELETE().build());
    }

    protected static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    // ---------- Dựng kịch bản qua admin API ----------

    public record TestApp(long partnerId, String partnerKey) {
    }

    protected TestApp createApp(String redirectDomain) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "test app");
        if (redirectDomain != null) {
            body.put("redirectDomain", redirectDomain);
        }
        Response response = adminPost("/admin/apps", body);
        assertThat(response.status()).as(response.body()).isEqualTo(201);
        JsonNode node = response.json();
        return new TestApp(node.get("partnerId").asLong(), node.get("partnerKey").asString());
    }

    protected long createShop() {
        Response response = adminPost("/admin/shops", Map.of("name", "test shop"));
        assertThat(response.status()).as(response.body()).isEqualTo(201);
        return response.json().get("shopId").asLong();
    }

    // ---------- Ủy quyền như nhà bán trên trình duyệt ----------

    protected static final String REDIRECT_URI = "https://seller.test/w/0190d6a4-0000-7000-8000-000000000001/shops/callback";

    // Bấm "Confirm Authorization" trên trang ủy quyền. Trả response 302 (hoặc trang lỗi).
    protected Response confirm(TestApp app, long shopId, int days, String redirectUri, String state) {
        Map<String, String> form = new LinkedHashMap<>();
        form.put("partner_id", Long.toString(app.partnerId()));
        form.put("redirect_uri", redirectUri);
        form.put("shop_id", Long.toString(shopId));
        form.put("authorization_days", Integer.toString(days));
        if (state != null) {
            form.put("state", state);
        }
        return postForm(apiBase + "/auth/confirm", form);
    }

    // Ủy quyền xong, trả code lấy từ redirect.
    protected String authorize(TestApp app, long shopId) {
        return authorize(app, shopId, 365);
    }

    protected String authorize(TestApp app, long shopId, int days) {
        Response response = confirm(app, shopId, days, REDIRECT_URI, null);
        assertThat(response.status()).as(response.body()).isEqualTo(302);
        return UriComponentsBuilder.fromUriString(response.location()).build().getQueryParams().getFirst("code");
    }

    // ---------- Gọi API Shopee có ký ----------

    protected long now() {
        return clock.instant().getEpochSecond();
    }

    protected String publicUrl(TestApp app, String path, long timestamp) {
        String sign = ShopeeSigner.sign(app.partnerKey(), ShopeeSigner.publicBaseString(app.partnerId(), path, timestamp));
        return apiBase + path + "?partner_id=" + app.partnerId() + "&timestamp=" + timestamp + "&sign=" + sign;
    }

    protected Response publicPost(TestApp app, String path, Map<String, Object> body) {
        return postJson(publicUrl(app, path, now()), body);
    }

    protected Response tokenGet(TestApp app, long shopId, String code) {
        return publicPost(app, TOKEN_GET, Map.of("code", code, "partner_id", app.partnerId(), "shop_id", shopId));
    }

    protected Response refresh(TestApp app, long shopId, String refreshToken) {
        return publicPost(app, TOKEN_REFRESH,
                Map.of("refresh_token", refreshToken, "partner_id", app.partnerId(), "shop_id", shopId));
    }

    protected Response shopGet(TestApp app, String path, long shopId, String accessToken) {
        long timestamp = now();
        String sign = ShopeeSigner.sign(app.partnerKey(),
                ShopeeSigner.shopBaseString(app.partnerId(), path, timestamp, accessToken, shopId));
        return get(apiBase + path + "?partner_id=" + app.partnerId() + "&timestamp=" + timestamp
                + "&access_token=" + accessToken + "&shop_id=" + shopId + "&sign=" + sign);
    }

    public record Tokens(String accessToken, String refreshToken) {
    }

    // App mới, Shop mới, ủy quyền và đổi code lấy token: điểm xuất phát của các test token.
    protected record Connected(TestApp app, long shopId, Tokens tokens) {
    }

    protected Connected connect() {
        TestApp app = createApp(null);
        long shopId = createShop();
        Response response = tokenGet(app, shopId, authorize(app, shopId));
        assertThat(response.status()).as(response.body()).isEqualTo(200);
        return new Connected(app, shopId, tokens(response));
    }

    protected Tokens tokens(Response response) {
        JsonNode node = response.json();
        return new Tokens(node.get("access_token").asString(), node.get("refresh_token").asString());
    }

    protected static void assertShopeeError(Response response, int status, String error, String message) {
        assertThat(response.status()).as(response.body()).isEqualTo(status);
        JsonNode node = JsonMapper.builder().build().readTree(response.body());
        assertThat(node.get("error").asString()).as(response.body()).isEqualTo(error);
        assertThat(node.get("message").asString()).as(response.body()).isEqualTo(message);
        assertThat(node.get("request_id").asString()).matches("[0-9a-f]{32}");
    }
}
