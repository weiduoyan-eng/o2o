package com.o2o.identity.dto;

/**
 * POST /api/v1/referral/bind 响应体
 *
 * @param bound      当前是否存在有效绑定关系
 * @param referrerId 实际生效的推广码（首次为本次入参，重复为原绑定值）
 * @param bindTime   绑定时间（秒级 yyyy-MM-dd HH:mm:ss）
 * @param firstBind  本次是否为首次绑定
 */
public record ReferralBindResponse(
        boolean bound,
        String referrerId,
        String bindTime,
        boolean firstBind
) {}
