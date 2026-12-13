package com.keycheck.shopping.dto;

import com.keycheck.shopping.domain.Channel;
import com.keycheck.shopping.domain.StockStatus;
import com.keycheck.shopping.service.PriceRules;
import java.time.LocalDate;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 상세의 가격 카드 하나 (판매 단위 하나) */
@Getter
@RequiredArgsConstructor
public class OfferResponse {

  /** 판매글 id (클릭 기록에 쓴다) */
  private final long listingId;

  /** 몰 이름 */
  private final String shopLabel;

  /** 스마트스토어면 "스마트스토어", 자사몰이면 null */
  private final String channelLabel;

  /** 몰별 차이(윤활 상태, 핀 수 등). 없으면 null */
  private final String variantNote;

  /** 여러 스위치 중 고르는 판매글인지 */
  private final boolean multiSwitch;

  /** 몰에 표시된 가격(원) */
  private final int priceKrw;

  /** 묶음 수량. 모르면 null */
  private final Integer packQuantity;

  /** 개당 가격(원). 모르면 null */
  private final Integer unitPriceKrw;

  private final StockStatus stockStatus;
  private final LocalDate checkedOn;

  /** 확인 날짜가 오늘(한국 날짜)에서 14일 넘게 지났는지 */
  private final boolean stale;

  /** 최저 카드인지: 개당 가격이 최저 개당 가격과 같고, 오래되지 않았고, 품절이 아니다 */
  private final boolean cheapest;

  /** 유입 표시를 붙인 몰 상품 주소 */
  private final String url;

  public static OfferResponse from(OfferView offer, LocalDate today, Integer lowestUnit) {
    boolean stale = PriceRules.isStale(offer.getCheckedOn(), today);
    boolean cheapest =
        lowestUnit != null
            && lowestUnit.equals(offer.getUnitPriceKrw())
            && !stale
            && offer.getStockStatus() != StockStatus.SOLD_OUT;
    return new OfferResponse(
        offer.getListingId(),
        offer.getShop().getLabel(),
        offer.getChannel() == Channel.SMARTSTORE ? offer.getChannel().getLabel() : null,
        offer.getVariantNote(),
        offer.isMultiSwitch(),
        offer.getPriceKrw(),
        offer.getPackQuantity(),
        offer.getUnitPriceKrw(),
        offer.getStockStatus(),
        offer.getCheckedOn(),
        stale,
        cheapest,
        offer.getUrl());
  }
}
