package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee;

// Ví dụ chép nguyên văn từ tài liệu Shopee Open Platform, dùng làm fixture cho bộ test tuân thủ (spec G1, seam 2).
// Mỗi hằng số ghi URL, ngày tra và "Last Updated" của trang. Trang API reference không có "Last Updated"; ghi ngày mới
// nhất trong bảng "Update Log" của trang đó. Tra bằng trình duyệt tích hợp ngày 2026-11-29.
// Ghi chép đầy đủ (kể cả điểm mâu thuẫn giữa các trang): docs/research/2026-11-shopee-auth.md (repo docs).
//
// Không sửa nội dung các hằng số, kể cả chỗ tài liệu sai cú pháp: fixture là bằng chứng tài liệu nói gì.
final class ShopeeDocFixtures {

    private ShopeeDocFixtures() {
    }

    // https://open.shopee.com/developer-guide/16 ("API calls"), Last Updated: 2025-11-21, tra 2026-11-29.
    // Mục "Signature calculation", ví dụ Shop API.
    static final String SIGNING_SHOP_BASE_STRING =
            "2001887/api/v2/shop/get_shop_info165571443159777174636562737266615546704c6d14701711";

    // Cùng trang, ví dụ Public API.
    static final String SIGNING_PUBLIC_BASE_STRING = "2001887/api/v2/public/get_shops_by_partner1655714431";

    // https://open.shopee.com/developer-guide/20 ("Authorization and Authentication"), Last Updated: 2026-07-24,
    // tra 2026-11-29. Mục "Authorization Link Examples", Production Environment.
    static final String AUTH_LINK_EXAMPLE =
            "https://open.shopee.com/auth?partner_id=10090&auth_type=seller&redirect_uri=https://open.shopee.com&response_type=code";

    // Cùng trang, mục "Authorizing from a shop account", bước 5: trang chuyển về redirect_uri kèm code và shop_id.
    static final String AUTH_REDIRECT_EXAMPLE = "https://open.shopee.com/?code=xxxxxxxxxx&shop_id=xxxxxx";

    // Cùng trang: thông báo khi domain của redirect_uri không khớp Redirect URL Domain khai trong Console.
    static final String REDIRECT_DOMAIN_MISMATCH_MESSAGE =
            "The domain of redirect_uri is not consistent with the Redirect URL Domain declared in console";

    // https://open.shopee.com/documents/v2/v2.public.get_access_token?module=104&type=1, Update Log mới nhất 2026-07-13,
    // tra 2026-11-29. "Response Example". NGUYÊN VĂN, kể cả thiếu dấu phẩy sau "message" (JSON không hợp lệ) và
    // expire_in trông như Unix timestamp dù mô tả ghi "in seconds" (AS-11). Test chỉ lấy tên khóa bằng regex.
    static final String GET_ACCESS_TOKEN_RESPONSE_EXAMPLE = """
            {
                "error": "",
                "message": ""
                "request_id": "f2a678875e669fdbdb4cbc6a9a18b895",
                "shop_id_list": [368765100, 368765098, 368765097],
                "access_token": "6b5a46716e474d6f6e59777659459849",
                "refresh_token": "4c7259534969484e71734d695a6e0d55",
                "expire_in": 1767001812
            }""";

    // https://open.shopee.com/documents/v2/v2.public.refresh_access_token?module=104&type=1, Update Log mới nhất
    // 2026-07-13, tra 2026-11-29. "Response Example".
    static final String REFRESH_ACCESS_TOKEN_RESPONSE_EXAMPLE = """
            {
                "error": "",
                "message": "",
                "request_id": "83089a02e46d77b64882c0c93aba5267",
                "partner_id": 2001887,
                "shop_id": 322300222,
                "access_token": "71594a4c54537649697341796363674a",
                "refresh_token": "516c6b577753554375764a63704d7245",
                "expire_in": 14400
            }""";

    // Cùng trang refresh_access_token, "Error Example".
    static final String REFRESH_ACCESS_TOKEN_ERROR_EXAMPLE = """
            {
                "error": "error_auth",
                "message": "Invalid refresh_token.",
                "request_id": "d95d6db199da20e3fe1c913a54dc6746"
            }""";

    // https://open.shopee.com/documents/v2/v2.shop.get_shop_info?module=92&type=1, Update Log mới nhất 2026-05-19,
    // tra 2026-11-29. Bảng "Common Error Codes" (mở rộng ở mục Error Codes). Chỉ chép các dòng sim dùng.
    // "invalid_acceess_token" (ba chữ e) là đúng chính tả của tài liệu.
    static final String[][] COMMON_ERRORS = {
            {"error_auth", "partner_id is invalid"},
            {"error_param", "There is no partner_id in query."},
            {"error_param", "Partner_id is invalid, should be an integer between 0 and 4294967295."},
            {"error_param", "Timestamp is invalid, should be an integer between 0 and 4294967295."},
            {"error_param", "shop_id is invalid, should be an integer between 0 and 4294967295."},
            {"error_param", "no timestamp"},
            {"error_param", "There is no sign in query."},
            {"error_sign", "Wrong sign."},
            {"error_param", "Timestamp is expired."},
            {"error_param", "There is no access_token in query."},
            {"error_param", "There is no shop_id in query."},
            {"invalid_acceess_token", "Invalid access_token, please have a check."},
            {"error_auth", "Invalid partner_id or shopid."},
            {"error_param", "Permission denied. This API is currently offline or the request path is incorrect."},
    };

    // Bảng "Business Error Codes" của trang get_access_token (BUSINESS_ERRORS_TOKEN_GET) và refresh_access_token
    // (BUSINESS_ERRORS_REFRESH), cùng nguồn và ngày tra như hai ví dụ response ở trên. Chỉ chép các dòng sim dùng.
    // "{msg}" là chỗ tài liệu điền chi tiết; "error ,please" (khoảng trắng trước dấu phẩy) là nguyên văn.
    static final String[][] BUSINESS_ERRORS_TOKEN_GET = {
            {"invalid_code", "The code is expired or used or invalid, please check the code."},
            {"invalid_shop_id", "The code or shop_id is wrong, please check the code or the shop_id."},
            {"error_param", "Wrong parameters, detail: {msg}."},
            {"error_server", "Something wrong. Please try later."},
    };
    static final String[][] BUSINESS_ERRORS_REFRESH = {
            {"refresh_token_expired", "Your refresh_token expired."},
            {"shop_access_expired", "Your access to shop has expired."},
            {"error_shop_refresh_token", "Your refresh token is error ,please check refresh token or shopid."},
    };

    static final String INVALID_CODE_ERROR = "invalid_code";
    static final String INVALID_CODE_MESSAGE = "The code is expired or used or invalid, please check the code.";

    // Trang refresh_access_token, "Business Error Codes".
    static final String REFRESH_TOKEN_EXPIRED_ERROR = "refresh_token_expired";
    static final String REFRESH_TOKEN_EXPIRED_MESSAGE = "Your refresh_token expired.";
    static final String SHOP_ACCESS_EXPIRED_ERROR = "shop_access_expired";
    static final String SHOP_ACCESS_EXPIRED_MESSAGE = "Your access to shop has expired.";
}
