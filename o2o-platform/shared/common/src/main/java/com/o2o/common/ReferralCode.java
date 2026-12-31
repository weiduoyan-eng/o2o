package com.o2o.common;

public final class ReferralCode {
    private ReferralCode() {}

    public static String normalize(String value) {
        String code = value == null ? "" : value.strip();
        if (code.isBlank() || code.codePointCount(0,code.length())>64 || code.codePoints().anyMatch(Character::isISOControl))
            throw new BizException(ErrorCode.INVALID_PARAMETER,"Invalid referral code");
        return code;
    }
}
