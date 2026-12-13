package com.keycheck.shopping.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public class SheetListing {
  private final String listingKey;
  private final String productKey;
  private final String variantNote;
  private final boolean multiSwitch;
  /** listings.csv의 행 번호(머리글이 1행). 가져오기 오류를 알릴 때 쓴다. */
  private final int rowNumber;
}
