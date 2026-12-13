package com.keycheck.shopping.dto;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 목록 정렬. 브랜드 순으로 만든 목록을 안정 정렬하므로 정렬 기준이 같으면 브랜드 순이다. */
@Getter
@RequiredArgsConstructor
public enum SwitchSort {
  /** 브랜드 순 (만든 순서 그대로) */
  BRAND("brand", (a, b) -> 0),
  /** 개당 가격 낮은 순. UNIT 타일 뒤에 NO_UNIT, STALE, SOLD_OUT 순. 같은 상태 안에서는 대표 개당 가격 순이고 모르면 뒤 */
  PRICE(
      "price",
      Comparator.comparing(SwitchTileResponse::getPriceKind)
          .thenComparing(
              SwitchTileResponse::getUnitPrice,
              Comparator.nullsLast(Comparator.<Integer>naturalOrder()))),
  /** 판매 몰 많은 순 */
  SHOPS("shops", Comparator.comparingInt(SwitchTileResponse::getShopCount).reversed());

  private final String code;
  private final Comparator<SwitchTileResponse> comparator;

  public static Optional<SwitchSort> byCode(String code) {
    return Arrays.stream(values()).filter(value -> value.code.equals(code)).findFirst();
  }
}
