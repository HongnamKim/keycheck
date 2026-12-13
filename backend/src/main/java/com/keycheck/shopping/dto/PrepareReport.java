package com.keycheck.shopping.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 부품 가격 준비 결과 */
@Getter
@RequiredArgsConstructor
public class PrepareReport {
  /** 시트에 없던 판매글 수 */
  private final int newListings;
  /** 그중 상품 키를 채운 수 */
  private final int matched;
  /** 그중 상품 키가 빈칸인 수 */
  private final int unmatched;
  /** 제안한 새 상품 수 */
  private final int newProducts;

  @Override
  public String toString() {
    return "newListings=" + newListings + ", matched=" + matched + ", unmatched=" + unmatched
        + ", newProducts=" + newProducts;
  }
}
