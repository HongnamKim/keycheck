package com.keycheck.shopping.dto;

import com.keycheck.shopping.domain.Product;
import com.keycheck.shopping.service.PriceRules;
import java.time.LocalDate;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 목록 타일 하나 */
@Getter
@RequiredArgsConstructor
public class SwitchTileResponse {

  /** 상품 키 (상세 주소에 쓴다) */
  private final String key;

  private final String brand;
  private final String nameKo;

  /** LINEAR, TACTILE, CLICKY. 모르면 null */
  private final String switchType;

  private final boolean silent;
  private final boolean magnetic;

  /** 타일 가격 상태 */
  private final PriceKind priceKind;

  /**
   * 대표 판매 단위의 개당 가격(원). 모르면 null. 대표 판매 단위: UNIT은 개당 가격이 가장 싼 것, NO_UNIT은 몰 표시 가격이 가장 싼 것,
   * STALE·SOLD_OUT은 상세 맨 위 카드
   */
  private final Integer unitPrice;

  /** 대표 판매 단위의 묶음 수량. 모르면 null */
  private final Integer packQuantity;

  /** 대표 판매 단위의 몰 표시 가격(원) */
  private final Integer price;

  /** STALE일 때 품절 아닌 판매 단위의 가장 늦은 확인 날짜. 아니면 null */
  private final LocalDate lastCheckedOn;

  /** 판매 몰 수 (채널은 따로 세지 않는다) */
  private final int shopCount;

  /** 판매 몰이 한 곳이면 몰 이름, 여러 곳이면 null */
  private final String shopLabel;

  /** 상품 사진(가로 640px 이하 WebP) 주소. 없으면 null */
  private final String imageUrl;

  /** @param photo 상품 사진. 없으면 null */
  public static SwitchTileResponse from(
      Product product, List<OfferView> offers, ProductPhoto photo, LocalDate today) {
    TilePrice price = PriceRules.tilePrice(offers, today);
    int shopCount = PriceRules.shopCount(offers);
    return new SwitchTileResponse(
        product.getProductKey(),
        product.getBrand(),
        product.getNameKo(),
        product.getSwitchType() == null ? null : product.getSwitchType().name(),
        product.isSilent(),
        product.isMagnetic(),
        price.getKind(),
        price.getUnitPrice(),
        price.getPackQuantity(),
        price.getPrice(),
        price.getLastCheckedOn(),
        shopCount,
        shopCount == 1 ? offers.getFirst().getShop().getLabel() : null,
        photo == null ? null : photo.getUrl());
  }
}
