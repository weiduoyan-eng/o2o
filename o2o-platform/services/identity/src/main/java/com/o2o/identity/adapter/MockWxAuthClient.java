package com.o2o.identity.adapter;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 开发态微信适配器：由 code 确定性派生 openid/unionid，无需微信资质即可联调。
 */
@Component
@ConditionalOnProperty(name = "o2o.wx.mock", havingValue = "true", matchIfMissing = true)
public class MockWxAuthClient implements WxAuthClient {

    @Override
    public WxSession code2session(String code) {
        String suffix = Integer.toHexString(code.hashCode());
        return new WxSession("oMOCK_" + suffix, "uMOCK_" + suffix);
    }
}
