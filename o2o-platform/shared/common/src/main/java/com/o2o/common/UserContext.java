package com.o2o.common;

/**
 * 当前登录用户上下文（ThreadLocal）
 */
public final class UserContext {

    private static final ThreadLocal<CurrentUser> HOLDER = new ThreadLocal<>();

    private UserContext() {}

    public record CurrentUser(String userId, Role role) {}

    public static void set(String userId, Role role) {
        HOLDER.set(new CurrentUser(userId, role));
    }

    public static CurrentUser get() {
        return HOLDER.get();
    }

    public static String userId() {
        CurrentUser u = get();
        return u == null ? null : u.userId();
    }

    public static boolean hasRole(Role role) {
        CurrentUser u = get();
        return u != null && u.role() == role;
    }

    public static void clear() {
        HOLDER.remove();
    }
}
