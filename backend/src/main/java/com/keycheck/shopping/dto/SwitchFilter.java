package com.keycheck.shopping.dto;

import com.keycheck.shopping.domain.Product;
import com.keycheck.shopping.domain.Shop;
import com.keycheck.shopping.domain.StockStatus;
import com.keycheck.shopping.domain.SwitchType;
import com.keycheck.shopping.service.SearchText;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 목록 필터. 서로 다른 필터는 모두 함께 걸고(AND), 브랜드·몰은 고른 것 중 하나(OR)다. */
@Getter
@RequiredArgsConstructor
public class SwitchFilter {

  /** 앞뒤 공백을 지우고 100자에서 자른 검색어. 비었으면 걸지 않는다 */
  private final String query;

  /** null이면 모든 종류 */
  private final SwitchType type;

  private final boolean silent;
  private final boolean magnetic;

  /** 품절 아닌 판매 단위가 있는 상품만 */
  private final boolean inStock;

  /** 앞뒤 공백을 지우고 소문자로 바꾼 브랜드들. 이 중 하나와 같은(대소문자 무시) 상품만. 비었으면 걸지 않는다 */
  private final Set<String> brands;

  /** 이 몰들 중 한 곳의 판매 단위가 있는 상품만. 비었으면 걸지 않는다 */
  private final Set<Shop> shops;

  public boolean matches(Product product, List<OfferView> offers) {
    return (type == null || product.getSwitchType() == type)
        && (!silent || product.isSilent())
        && (!magnetic || product.isMagnetic())
        && (!inStock
            || offers.stream().anyMatch(offer -> offer.getStockStatus() != StockStatus.SOLD_OUT))
        && (brands.isEmpty() || brands.contains(product.getBrand().toLowerCase(Locale.ROOT)))
        && (shops.isEmpty() || offers.stream().anyMatch(offer -> shops.contains(offer.getShop())))
        && (query.isEmpty() || SearchText.matches(query, searchFields(product)));
  }

  /** 브랜드, 한글 이름, 영문 이름(있으면), 별칭 */
  private static List<String> searchFields(Product product) {
    List<String> fields = new ArrayList<>();
    fields.add(product.getBrand());
    fields.add(product.getNameKo());
    if (product.getNameEn() != null) {
      fields.add(product.getNameEn());
    }
    fields.addAll(product.getAliases());
    return fields;
  }
}
