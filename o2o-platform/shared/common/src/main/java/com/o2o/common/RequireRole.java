package com.o2o.common;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 声明接口允许访问的角色，由 RoleCheckInterceptor 校验 UserContext。
 * 不标注表示不做角色限制（仅依赖 AuthFilter 的 Bearer 鉴权）。
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireRole {
    Role[] value();
}
