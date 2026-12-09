package com.finlogix.common.security;

import com.finlogix.common.enums.RoleCode;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares the FinLogix RBAC roles permitted to invoke a controller class or
 * handler method. Evaluated by {@link JwtAuthInterceptor}.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireRoles {

    RoleCode[] value();
}
