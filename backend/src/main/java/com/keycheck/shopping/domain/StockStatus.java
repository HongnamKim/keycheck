package com.keycheck.shopping.domain;

import java.util.Arrays;
import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 재고 상태 (CSV의 stock_status 값) */
@Getter
@RequiredArgsConstructor
public enum StockStatus {
  ON_SALE("not_marked_sold_out"),
  LOW_STOCK("low_stock"),
  SOLD_OUT("sold_out");

  private final String code;

  public static Optional<StockStatus> byCode(String code) {
    return Arrays.stream(values()).filter(value -> value.code.equals(code)).findFirst();
  }
}
