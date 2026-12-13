package com.keycheck.shopping.service;

import com.keycheck.shopping.dto.MatchResult;
import com.keycheck.shopping.dto.NewListing;
import com.keycheck.shopping.dto.SheetProduct;
import java.util.List;

/** 새 판매글을 알려진 상품에 묶거나, 맞는 상품이 없으면 새 상품을 제안한다. */
public interface ListingMatcher {
  MatchResult match(List<SheetProduct> known, List<NewListing> listings);
}
