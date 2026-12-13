package com.keycheck.shopping.dto;

import com.keycheck.shopping.domain.Shop;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 상품 사진: 축소본 공개 주소와 사진을 가져온 몰 */
@Getter
@RequiredArgsConstructor
public class ProductPhoto {
  private final String url;
  private final Shop shop;
}
