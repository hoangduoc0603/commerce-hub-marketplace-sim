package io.github.hoangduoc0603.commercehub.marketplacesim.core.adapter.in.admin;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// Đánh dấu controller của admin API: chỉ phục vụ trên cổng admin (AdminPortConfiguration).
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@interface AdminApi {
}
