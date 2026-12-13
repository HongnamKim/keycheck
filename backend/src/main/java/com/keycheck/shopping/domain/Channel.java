package com.keycheck.shopping.domain;

import java.util.Arrays;
import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 판매 채널 */
@Getter
@RequiredArgsConstructor
public enum Channel {
  WEB("official_web", "자사몰"),
  SMARTSTORE("naver_smartstore", "스마트스토어");

  private final String code;
  private final String label;

  public static Optional<Channel> byCode(String code) {
    return Arrays.stream(values()).filter(value -> value.code.equals(code)).findFirst();
  }
}
