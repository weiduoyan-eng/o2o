package com.o2o.identity.adapter;

/**
 * 微信登录凭证交换适配器（可替换，Mock / 真实由配置切换）
 */
public interface WxAuthClient {

    /**
     * @param code wx.login 获取的临时凭证
     * @return 微信会话
     */
    WxSession code2session(String code);

    record WxSession(String openid, String unionid) {}
}
