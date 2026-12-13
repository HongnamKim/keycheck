package com.keycheck.shopping.service;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 부품 가격 가져오기 결과 */
@Getter
@RequiredArgsConstructor
public class ShoppingImportReport {
  private final int productsCreated;
  private final int productsUpdated;
  private final int productsDeleted;
  private final int listingsCreated;
  private final int listingsUpdated;
  /** 이번에 새로 숨긴 판매글 수 */
  private final int listingsHidden;
  private final int pricesAdded;
  private final int pricesReplaced;
  /** 숨기지 않았고 상품에 묶이지 않은 판매글 수 */
  private final int unmappedListings;

  @Override
  public String toString() {
    return "productsCreated=" + productsCreated + ", productsUpdated=" + productsUpdated
        + ", productsDeleted=" + productsDeleted + ", listingsCreated=" + listingsCreated
        + ", listingsUpdated=" + listingsUpdated + ", listingsHidden=" + listingsHidden
        + ", pricesAdded=" + pricesAdded + ", pricesReplaced=" + pricesReplaced
        + ", unmappedListings=" + unmappedListings;
  }
}
