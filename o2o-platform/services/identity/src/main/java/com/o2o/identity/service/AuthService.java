package com.o2o.identity.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.common.JwtUtil;
import com.o2o.common.Role;
import com.o2o.identity.adapter.WxAuthClient;
import com.o2o.identity.domain.User;
import com.o2o.identity.dto.RefreshResponse;
import com.o2o.identity.dto.ReferralBindResponse;
import com.o2o.identity.dto.UserProfileResponse;
import com.o2o.identity.dto.WxLoginResponse;
import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 微信登录：凭证交换 → 首次建档 → referrerId 静默归因 → 签发 JWT
 */
@Service
public class AuthService {

    private static final DateTimeFormatter ID_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final JdbcTemplate jdbc;
    private final WxAuthClient wxAuthClient;
    private final JwtUtil jwtUtil;

    @Value("${o2o.jwt.expire-seconds:604800}")
    private long expireSeconds;

    public AuthService(JdbcTemplate jdbc, WxAuthClient wxAuthClient, JwtUtil jwtUtil) {
        this.jdbc = jdbc;
        this.wxAuthClient = wxAuthClient;
        this.jwtUtil = jwtUtil;
    }

    @Transactional
    public WxLoginResponse login(String code, String referrerId) {
        WxAuthClient.WxSession session = wxAuthClient.code2session(code);
        if (session == null || session.openid() == null || session.openid().isBlank()) {
            throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE, "wechat session invalid");
        }

        User user = findByOpenid(session.openid(), false);
        boolean isNewUser = false;
        if (user == null) {
            try {
                user = createUser(session);
                isNewUser = true;
            } catch (DuplicateKeyException concurrentLogin) {
                // A locking read observes the winner even under MySQL REPEATABLE READ.
                user = findByOpenid(session.openid(), true);
                if (user == null) throw concurrentLogin;
            }
        }

        if (referrerId != null && !referrerId.isBlank()) {
            bindReferral(user.id(), referrerId, "SOLAR_CODE");
        }

        String token = jwtUtil.generate(String.valueOf(user.id()), Role.CONSUMER);
        String displayUserId = displayUserId(String.valueOf(user.id()));
        return new WxLoginResponse(token, expireSeconds, displayUserId, isNewUser);
    }

    /**
     * 刷新 JWT：身份以 Authorization Bearer 为准；
     * body.refreshToken 可选，提供时校验其 subject 与当前用户一致，防止越权换票。
     */
    public RefreshResponse refresh(String authorizationHeader, String refreshToken) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "Bearer token required");
        }
        String bearerToken = authorizationHeader.substring(7);
        Claims bearerClaims = jwtUtil.parse(bearerToken);

        String userId = bearerClaims.getSubject();
        Role role;
        try {
            role = Role.valueOf(String.valueOf(bearerClaims.get("role")));
        } catch (RuntimeException e) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "Invalid token role");
        }

        if (refreshToken != null && !refreshToken.isBlank()) {
            try {
                Claims refreshClaims = jwtUtil.parse(refreshToken);
                if (!userId.equals(refreshClaims.getSubject())) {
                    throw new BizException(ErrorCode.FORBIDDEN, "refreshToken does not match current user");
                }
            } catch (BizException e) {
                throw e;
            } catch (Exception e) {
                throw new BizException(ErrorCode.UNAUTHORIZED, "Invalid or expired refreshToken");
            }
        }

        String newToken = jwtUtil.generate(userId, role);
        String displayUserId = displayUserId(userId);
        return new RefreshResponse(newToken, expireSeconds, displayUserId);
    }

    /**
     * 当前用户档案：openid 前4后3脱敏；未绑定归因时 referrerId/bindTime 为 null。
     */
    public UserProfileResponse profile(String internalUserId) {
        Long userId = parseInternalUserId(internalUserId);

        User user;
        try {
            user = jdbc.queryForObject(
                    "SELECT id, openid, unionid, nickname, status FROM t_user WHERE id = ?",
                    (rs, rowNum) -> new User(rs.getLong("id"), rs.getString("openid"),
                            rs.getString("unionid"), rs.getString("nickname"), rs.getString("status")),
                    userId);
        } catch (EmptyResultDataAccessException e) {
            throw new BizException(ErrorCode.NOT_FOUND, "User not found");
        }
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "User not found");
        }

        ReferralInfo referral = findReferral(userId);
        return new UserProfileResponse(
                displayUserId(internalUserId),
                user.nickname(),
                maskOpenid(user.openid()),
                referral == null ? null : referral.referrerId(),
                referral == null ? null : referral.bindTime()
        );
    }

    private ReferralInfo findReferral(Long userId) {
        return findReferral(userId,false);
    }

    private ReferralInfo findReferral(Long userId, boolean lock) {
        try {
            return jdbc.queryForObject(
                    "SELECT referrer_id, bind_time FROM t_referral WHERE user_id = ?" + (lock ? " FOR UPDATE" : ""),
                    (rs, rowNum) -> {
                        Timestamp bindTime = rs.getTimestamp("bind_time");
                        return new ReferralInfo(rs.getString("referrer_id"),
                                bindTime == null ? null : bindTime.toLocalDateTime().format(DISPLAY_TIME));
                    },
                    userId);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    private record ReferralInfo(String referrerId, String bindTime) {}

    private String maskOpenid(String openid) {
        if (openid == null || openid.length() <= 7) {
            return openid;
        }
        return openid.substring(0, 4) + "***" + openid.substring(openid.length() - 3);
    }

    public String displayUserId(String rawId) {
        try {
            long id = Long.parseLong(rawId);
            var dates = jdbc.query("SELECT created_at FROM t_user WHERE id=?",
                    (rs,row) -> rs.getTimestamp(1).toLocalDateTime(),id);
            return dates.isEmpty() ? rawId : "U" + dates.get(0).format(ID_DATE) + String.format("%04d",id);
        } catch (NumberFormatException e) {
            return rawId;
        }
    }

    private User findByOpenid(String openid, boolean lock) {
        try {
            return jdbc.queryForObject(
                    "SELECT id, openid, unionid, nickname, status FROM t_user WHERE openid = ?" + (lock ? " FOR UPDATE" : ""),
                    (rs, rowNum) -> new User(rs.getLong("id"), rs.getString("openid"),
                            rs.getString("unionid"), rs.getString("nickname"), rs.getString("status")),
                    openid);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    private User createUser(WxAuthClient.WxSession session) {
        jdbc.update("INSERT INTO t_user(openid, unionid, nickname, status) VALUES(?,?,?,?)",
                session.openid(), session.unionid(), "用户***", "NORMAL");
        User created = findByOpenid(session.openid(),true);
        if (created == null) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "create user failed");
        }
        return created;
    }

    /**
     * POST /api/v1/referral/bind：首次绑定终身有效；
     * 重复绑定（含传入不同 referrerId）按幂等返回原绑定关系，不覆盖、不报错。
     */
    @Transactional
    public ReferralBindResponse bindReferral(String internalUserId, String referrerId, String source) {
        Long userId = parseInternalUserId(internalUserId);
        String finalSource = (source == null || source.isBlank()) ? "SOLAR_CODE" : source;
        ReferralBinding binding = bindReferral(userId, referrerId, finalSource);
        return new ReferralBindResponse(true, binding.referrerId(), binding.bindTime(), binding.firstBind());
    }

    /**
     * 首次绑定终身有效；已绑定任何 referrerId 都直接返回，不覆盖。
     */
    private ReferralBinding bindReferral(Long userId, String referrerId, String source) {
        referrerId = com.o2o.common.ReferralCode.normalize(referrerId);
        var owner = jdbc.queryForList("SELECT id FROM t_user WHERE id=? FOR UPDATE",Long.class,userId);
        if (owner.isEmpty()) throw new BizException(ErrorCode.NOT_FOUND,"User not found");
        ReferralInfo existing = findReferral(userId,true);
        if (existing != null) return new ReferralBinding(false,existing.referrerId(),existing.bindTime());
        jdbc.update("INSERT INTO t_referral(user_id,referrer_id,source,bind_time,bind_type) "
                + "VALUES(?,?,?,CURRENT_TIMESTAMP,?)",userId,referrerId,source,"SILENT");
        ReferralInfo created = findReferral(userId,true);
        return new ReferralBinding(true, created.referrerId(), created.bindTime());
    }

    private Long parseInternalUserId(String internalUserId) {
        try {
            return Long.valueOf(internalUserId);
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "Invalid user identity");
        }
    }

    private record ReferralBinding(boolean firstBind, String referrerId, String bindTime) {}
}
