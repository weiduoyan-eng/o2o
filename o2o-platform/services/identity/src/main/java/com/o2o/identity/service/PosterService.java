package com.o2o.identity.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.identity.dto.PosterResponse;
import com.o2o.identity.poster.PosterGenerator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;

/**
 * 生成带当前用户推广码的分享海报
 */
@Service
public class PosterService {

    private final PosterGenerator posterGenerator;
    private final AuthService authService;

    @Value("${o2o.poster.expire-seconds:86400}")
    private int expireSeconds;

    public PosterService(PosterGenerator posterGenerator, AuthService authService) {
        this.posterGenerator = posterGenerator;
        this.authService = authService;
    }

    public PosterResponse generate(String internalUserId, String scene, String productId) {
        String qrScene = "referrerId=" + authService.displayUserId(internalUserId);
        try {
            return new PosterResponse(
                    posterGenerator.generate(scene, productId, qrScene), qrScene, expireSeconds);
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "poster generation failed: " + e.getMessage());
        }
    }
}
