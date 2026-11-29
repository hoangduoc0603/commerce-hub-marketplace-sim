-- G1 ticket 13 (SIM-01..06): App, Shop, ủy quyền, mã ủy quyền, token, ghi đè giả định AS-xx.
-- DB marketplace_sim, không RLS, không workspace_id: sim là "sàn", không thuộc Workspace nào (spec G1 mục marketplace-sim).
-- Chạy bằng marketplace_sim_migrator sau SET ROLE marketplace_sim_owner (spring.flyway.init-sqls).
-- Migration đã merge thì KHÔNG sửa: muốn đổi thì thêm file mới (db-migration.md, mục "Bất biến sau khi merge").
-- Thời điểm (now) do app truyền vào từ Clock, không dùng now() của DB trong điều kiện hết hạn: test tua được đồng hồ.

-- Quyền cho runtime như hello: chỉ DML trên bảng và sequence của owner.
ALTER DEFAULT PRIVILEGES FOR ROLE marketplace_sim_owner
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO marketplace_sim_app;
ALTER DEFAULT PRIVILEGES FOR ROLE marketplace_sim_owner
    GRANT USAGE, SELECT ON SEQUENCES TO marketplace_sim_app;

REVOKE TEMPORARY ON DATABASE marketplace_sim FROM PUBLIC;

-- partner_id và shop_id của Shopee là số nguyên 0..4294967295 (bảng Common Error Codes: "should be an integer between
-- 0 and 4294967295"). bigint đủ chứa; CHECK giữ đúng miền đó. Sequence bắt đầu ở số 7 chữ số như ví dụ tài liệu
-- (partner_id 2001887, shop_id 14701711) để ID sim trông giống thật, không trùng ví dụ.
CREATE SEQUENCE app_partner_id_seq START WITH 2100001 MAXVALUE 4294967295;
CREATE SEQUENCE shop_shop_id_seq START WITH 100000001 MAXVALUE 4294967295;

-- App của nhà phát triển trên Open Platform (SIM-03: nhiều App).
CREATE TABLE app (
    partner_id      bigint      PRIMARY KEY CHECK (partner_id BETWEEN 0 AND 4294967295),
    -- Khóa HMAC. Sim lưu thô: đây là khóa giả của môi trường test, sim phải đọc được để tính chữ ký.
    partner_key     text        NOT NULL CHECK (char_length(partner_key) BETWEEN 16 AND 128),
    name            text        NOT NULL CHECK (char_length(name) BETWEEN 1 AND 100),
    -- "Redirect URL Domain" khai trong Console. NULL thì không kiểm domain của redirect_uri (như tài liệu).
    redirect_domain text        CHECK (char_length(redirect_domain) BETWEEN 1 AND 253),
    created_at      timestamptz NOT NULL
);

CREATE TABLE shop (
    shop_id    bigint      PRIMARY KEY CHECK (shop_id BETWEEN 0 AND 4294967295),
    name       text        NOT NULL CHECK (char_length(name) BETWEEN 1 AND 100),
    -- Mã vùng của get_shop_info (VN, SG, MY...). G1 chỉ dùng VN.
    region     text        NOT NULL CHECK (region ~ '^[A-Z]{2}$'),
    -- get_shop_info: NORMAL, BANNED, FROZEN. G1 chỉ tạo NORMAL.
    status     text        NOT NULL CHECK (status IN ('NORMAL', 'BANNED', 'FROZEN')),
    created_at timestamptz NOT NULL
);

-- Quan hệ ủy quyền App × Shop. Ủy quyền lại thì ghi đè auth_time và expire_time (get_shop_info trả hai cột này).
CREATE TABLE shop_authorization (
    partner_id  bigint      NOT NULL REFERENCES app (partner_id),
    shop_id     bigint      NOT NULL REFERENCES shop (shop_id),
    auth_time   timestamptz NOT NULL,
    -- Hết hạn ủy quyền do nhà bán chọn, tối đa 365 ngày mặc định (SIM-05). ">=": admin "hết hạn ngay" đặt bằng now,
    -- có thể trùng auth_time khi đồng hồ chưa tiến.
    expire_time timestamptz NOT NULL CHECK (expire_time >= auth_time),
    PRIMARY KEY (partner_id, shop_id)
);

-- Mã ủy quyền: dùng một lần, hết hạn sau 10 phút (SIM-04).
CREATE TABLE authorization_code (
    code                   text        PRIMARY KEY,
    partner_id             bigint      NOT NULL REFERENCES app (partner_id),
    shop_id                bigint      NOT NULL REFERENCES shop (shop_id),
    created_at             timestamptz NOT NULL,
    expires_at             timestamptz NOT NULL,
    -- Hạn ủy quyền nhà bán đã chọn trên trang đồng ý; thành expire_time khi đổi code lấy token.
    authorization_expires_at timestamptz NOT NULL,
    -- Đánh dấu đã dùng bằng UPDATE ... WHERE used_at IS NULL: hai request cùng code chỉ một cái thắng.
    used_at                timestamptz
);

CREATE TABLE access_token (
    token      text        PRIMARY KEY,
    partner_id bigint      NOT NULL,
    shop_id    bigint      NOT NULL,
    created_at timestamptz NOT NULL,
    -- Refresh hoặc ủy quyền lại hạ cột này xuống tối đa now + 5 phút (access token cũ còn hiệu lực 5 phút, SIM-05).
    expires_at timestamptz NOT NULL,
    FOREIGN KEY (partner_id, shop_id) REFERENCES shop_authorization (partner_id, shop_id)
);
CREATE INDEX access_token_partner_shop_idx ON access_token (partner_id, shop_id);

CREATE TABLE refresh_token (
    token      text        PRIMARY KEY,
    partner_id bigint      NOT NULL,
    shop_id    bigint      NOT NULL,
    created_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL,
    -- Xoay vòng: dùng một lần (SIM-05). Đánh dấu như authorization_code.used_at.
    used_at    timestamptz,
    FOREIGN KEY (partner_id, shop_id) REFERENCES shop_authorization (partner_id, shop_id)
);
CREATE INDEX refresh_token_partner_shop_idx ON refresh_token (partner_id, shop_id);

-- Lớp thứ hai của cấu hình giả định (SIM-02): giá trị ghi đè qua admin API, thắng thuộc tính cấu hình.
-- Xóa dòng là quay về giá trị trong application.yaml.
CREATE TABLE sim_setting (
    key        text        PRIMARY KEY CHECK (char_length(key) BETWEEN 1 AND 200),
    value      text        NOT NULL CHECK (char_length(value) BETWEEN 1 AND 200),
    updated_at timestamptz NOT NULL
);
