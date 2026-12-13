package com.keycheck.shopping.domain;

import java.util.Arrays;
import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 몰 (CSV의 몰 코드와 화면 이름) */
@Getter
@RequiredArgsConstructor
public enum Shop {
  SWAGKEY("swagkey", "스웨그키"),
  GEONWORKS("geonworks", "지온웍스"),
  MONSTARGEAR("monstargear", "몬스타기어"),
  FUNKEYS("funkeys", "펀키스"),
  KEYNETIX("keynetix", "키네틱스"),
  SPM("spm", "SPM"),
  TXKEYBOARD("txkeyboard", "TX키보드");

  private final String code;
  private final String label;

  public static Optional<Shop> byCode(String code) {
    return Arrays.stream(values()).filter(value -> value.code.equals(code)).findFirst();
  }
}
