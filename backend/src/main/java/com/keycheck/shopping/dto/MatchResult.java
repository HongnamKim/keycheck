package com.keycheck.shopping.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import java.util.List;

/** 매처의 답: 판매글마다 묶은 답과 새로 제안한 상품 */
@Getter
@RequiredArgsConstructor
public class MatchResult {
  private final List<ListingMatch> matches;
  private final List<SheetProduct> newProducts;
}
