-- Ba role và database của marketplace-sim, theo mẫu hello (gitops/infra/pg-main/hello.yaml). Ticket 15 khai CR thật
-- trên lab; sửa CR đó thì sửa file này cùng lúc: test chỉ có giá trị khi quyền giống lab.
-- Không có role _lookup như hello: sim không có RLS, không cần hàm tra cứu SECURITY DEFINER chéo Workspace.
-- Testcontainers chạy script một lần bằng superuser "test" trên database "marketplace_sim". Mật khẩu chỉ dùng cho test.

CREATE ROLE marketplace_sim_owner NOLOGIN;
CREATE ROLE marketplace_sim_migrator LOGIN PASSWORD 'marketplace_sim_migrator_test' CONNECTION LIMIT 2
    IN ROLE marketplace_sim_owner;
CREATE ROLE marketplace_sim_app LOGIN PASSWORD 'marketplace_sim_app_test' CONNECTION LIMIT 10;

ALTER DATABASE marketplace_sim OWNER TO marketplace_sim_owner;
