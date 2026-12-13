package com.keycheck.shopping.dto;

import java.time.LocalDate;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 목록 타일에 보여 줄 가격. 금액·묶음 수량은 상태마다 정한 대표 판매 단위의 값이다 */
@Getter
@RequiredArgsConstructor
public class TilePrice {

  private final PriceKind kind;
  private final Integer unitPrice;
  private final Integer packQuantity;
  /** 몰 표시 가격(원) */
  private final Integer price;
  private final LocalDate lastCheckedOn;
}
