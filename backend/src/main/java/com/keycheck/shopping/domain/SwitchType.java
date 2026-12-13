package com.keycheck.shopping.domain;

import java.util.Arrays;
import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 스위치 종류 */
@Getter
@RequiredArgsConstructor
public enum SwitchType {
  LINEAR("리니어"),
  TACTILE("택타일"),
  CLICKY("클릭");

  private final String label;

  public static Optional<SwitchType> byLabel(String label) {
    return Arrays.stream(values()).filter(value -> value.label.equals(label)).findFirst();
  }
}
