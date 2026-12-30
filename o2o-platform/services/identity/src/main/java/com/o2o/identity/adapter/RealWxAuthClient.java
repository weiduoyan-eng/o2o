package com.o2o.identity.adapter;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * 真实微信 jscode2session 适配器。切 o2o.wx.mock=false 启用。
 */
@Component
@ConditionalOnProperty(name = "o2o.wx.mock", havingValue = "false")
public class RealWxAuthClient implements WxAuthClient {

    private static final String URL = "https://api.weixin.qq.com/sns/jscode2session";

    private final WxAuthProperties properties;
    private final RestClient restClient;

    public RealWxAuthClient(WxAuthProperties properties) {
        this.properties = properties;
        this.restClient = RestClient.create();
    }

    @Override
    public WxSession code2session(String code) {
        Map<?, ?> resp = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .scheme("https")
                        .host("api.weixin.qq.com")
                        .path("/sns/jscode2session")
                        .queryParam("appid", properties.getAppId())
                        .queryParam("secret", properties.getAppSecret())
                        .queryParam("js_code", code)
                        .queryParam("grant_type", "authorization_code")
                        .build())
                .retrieve()
                .body(Map.class);

        if (resp == null || resp.get("errcode") != null) {
            String err = resp == null ? "empty response" : String.valueOf(resp.get("errmsg"));
            throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE, "wx code2session failed: " + err);
        }
        String openid = (String) resp.get("openid");
        if (openid == null || openid.isBlank()) {
            throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE, "wx code2session: openid missing");
        }
        return new WxSession(openid, (String) resp.get("unionid"));
    }
}
