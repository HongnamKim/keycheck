package com.keycheck.shopping.dto;

import java.time.LocalDate;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 스위치 목록. 쪽 나눔 없이 걸러 낸 상품 전부다. */
@Getter
@RequiredArgsConstructor
public class ShoppingListResponse {

  private final List<SwitchTileResponse> items;

  /** 목록에 나오는 모든 상품의 브랜드(필터와 상관없이), 가나다순 */
  private final List<String> brands;

  /** 목록에 나오는 모든 상품을 파는 몰(필터와 상관없이), 몰 순서 */
  private final List<ShopFacetResponse> shops;

  /** 목록에 나오는 모든 판매 단위에서 가장 늦은 확인 날짜. 없으면 null */
  private final LocalDate checkedOn;
}
