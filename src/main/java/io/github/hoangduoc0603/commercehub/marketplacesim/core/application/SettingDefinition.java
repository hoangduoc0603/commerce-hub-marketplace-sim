package io.github.hoangduoc0603.commercehub.marketplacesim.core.application;

// Một giả định AS-xx (hoặc thông số) chỉnh được ở hai lớp (SIM-02): thuộc tính cấu hình là mặc định, admin API ghi đè.
// Phương ngữ khai danh sách định nghĩa của nó (SettingContributor); admin API chỉ nhận khóa có trong danh sách.
public interface SettingDefinition {

    String key();

    String description();

    // Giá trị từ application.yaml (lớp một), dạng chuỗi như khi ghi đè.
    String configuredValue();

    // Ném IllegalArgumentException với thông báo cho người gọi admin API khi giá trị không hợp lệ.
    void validate(String value);
}
