package com.keycheck.shopping.dto;

import java.time.LocalDate;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 사이트맵에 넣을 상품 하나 */
@Getter
@RequiredArgsConstructor
public class ShoppingSitemapItemResponse {

  /** 상품 키 */
  private final String key;

  /** 그 상품 판매 단위의 가장 늦은 확인 날짜(사이트맵 lastmod) */
  private final LocalDate lastModified;
}
