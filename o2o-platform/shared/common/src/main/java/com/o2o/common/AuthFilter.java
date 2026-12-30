package com.o2o.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Set;

/**
 * Bearer JWT 鉴权。公开路径（登录、商品浏览、三方回调、Mock 管理）放行。
 * 商品列表 / 详情免鉴权，但商品库存查询（/products/{id}/stock）需鉴权。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class AuthFilter extends OncePerRequestFilter {

    private static final Set<String> PUBLIC_EXACT = Set.of(
            "/api/v1/banners",
            "/api/v1/products"
    );

    private static final List<String> PUBLIC_PREFIXES = List.of(
            "/api/v1/auth/wx-login",
            "/api/v1/products/",
            "/api/v1/callbacks/",
            "/api/v2/callbacks/",
            "/posters/",
            "/mock/"
    );

    private static final List<String> PRIVATE_SUFFIXES = List.of("/stock");

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;

    @Value("${o2o.mock.auth-check:true}")
    private boolean enabled;

    public AuthFilter(JwtUtil jwtUtil, ObjectMapper objectMapper) {
        this.jwtUtil = jwtUtil;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String path = request.getRequestURI();
        boolean isPublic = isPublicPath(path);

        if (!enabled || isPublic) {
            chain.doFilter(request, response);
            return;
        }

        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            writeUnauthorized(response, "Bearer token required");
            return;
        }

        String token = auth.substring(7);
        try {
            Claims claims = jwtUtil.parse(token);
            String userId = claims.getSubject();
            Role role = Role.valueOf(String.valueOf(claims.get("role")));
            UserContext.set(userId, role);
        } catch (Exception e) {
            writeUnauthorized(response, "Invalid or expired token");
            return;
        }
        try {
            chain.doFilter(request, response);
        } finally {
            UserContext.clear();
        }
    }

    private boolean isPublicPath(String path) {
        if (PRIVATE_SUFFIXES.stream().anyMatch(path::endsWith)) {
            return false;
        }
        return PUBLIC_EXACT.contains(path) || PUBLIC_PREFIXES.stream().anyMatch(path::startsWith);
    }

    private void writeUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(401);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        ApiResponse<Void> body = ApiResponse.fail(ErrorCode.UNAUTHORIZED, message);
        objectMapper.writeValue(response.getWriter(), body);
    }
}
