package com.o2o.catalog.service;

import com.o2o.catalog.dto.GreetingCardRequest;
import com.o2o.catalog.dto.GreetingCardResponse;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import org.springframework.stereotype.Service;

/**
 * 手写祝福贺卡内容校验：1-20 字，超出返回 40001。
 * 长度按 Unicode 码点统计，兼容中文与 emoji；内容随订单快照固化。
 */
@Service
public class GreetingCardService {

    private static final int MAX_LENGTH = 20;

    public GreetingCardResponse submit(GreetingCardRequest request) {
        String content = request == null ? null : request.getContent();
        if (content == null || content.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "content must be 1-20 chars");
        }
        int length = content.codePointCount(0, content.length());
        if (length < 1 || length > MAX_LENGTH) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "content must be 1-20 chars");
        }
        return new GreetingCardResponse(true, length);
    }
}
