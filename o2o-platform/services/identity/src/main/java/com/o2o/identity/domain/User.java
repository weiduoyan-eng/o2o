package com.o2o.identity.domain;

public record User(Long id, String openid, String unionid, String nickname, String status) {}
