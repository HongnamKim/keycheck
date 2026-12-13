package com.keycheck.shopping.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 판매글 하나를 묶은 답. 묶을 상품을 모르면 productKey는 null이다. */
@Getter
@RequiredArgsConstructor
public class ListingMatch {
  private final String listingKey;
  private final String productKey;
  private final String variantNote;
  private final boolean multiSwitch;
}
