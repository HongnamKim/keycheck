package com.keycheck.shopping.dto;

import com.keycheck.shopping.domain.Shop;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 판매 몰 필터에 고를 수 있는 몰 하나 */
@Getter
@RequiredArgsConstructor
public class ShopFacetResponse {

  /** 몰 코드 (shop 필터 값) */
  private final String code;

  /** 몰 이름 */
  private final String label;

  public static ShopFacetResponse from(Shop shop) {
    return new ShopFacetResponse(shop.getCode(), shop.getLabel());
  }
}
