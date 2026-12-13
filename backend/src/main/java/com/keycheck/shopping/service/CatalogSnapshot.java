package com.keycheck.shopping.service;

import com.keycheck.shopping.domain.Product;
import com.keycheck.shopping.dto.OfferView;
import com.keycheck.shopping.dto.ProductPhoto;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 조회 한 번에 쓰는 상품과 보이는 판매 단위 */
@Getter
@RequiredArgsConstructor
public class CatalogSnapshot {

  /** 합쳐지지 않은 상품, 상품 키로 */
  private final Map<String, Product> products;

  /** 상품 id별 보이는 판매 단위: 숨기지 않은 판매글의 판매 단위 중 최신 가격이 있는 것. url에는 유입 표시가 붙어 있다 */
  private final Map<Long, List<OfferView>> offersByProductId;

  /** 합쳐진 상품 키 → 합쳐진 곳의 상품 키 */
  private final Map<String, String> mergedInto;

  /** 상품 id별 사진: 보이는 판매글 중 축소본이 있는, 가장 먼저 들어온 판매글의 사진 */
  private final Map<Long, ProductPhoto> photosByProductId;

  /** 그 상품의 보이는 판매 단위. 없으면 빈 목록 */
  public List<OfferView> offersOf(Product product) {
    return offersByProductId.getOrDefault(product.getId(), List.of());
  }

  /** 그 상품의 사진. 없으면 null */
  public ProductPhoto photoOf(Product product) {
    return photosByProductId.get(product.getId());
  }
}
