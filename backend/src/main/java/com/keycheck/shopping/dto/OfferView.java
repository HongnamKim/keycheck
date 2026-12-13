package com.keycheck.shopping.dto;

import com.keycheck.shopping.domain.Channel;
import com.keycheck.shopping.domain.Shop;
import com.keycheck.shopping.domain.StockStatus;
import java.time.LocalDate;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 가격 규칙이 보는 판매 단위 한 줄 */
@Getter
@RequiredArgsConstructor
public class OfferView {

  private final long listingId;
  private final Shop shop;
  private final Channel channel;
  private final String url;
  private final String variantNote;
  private final boolean multiSwitch;
  private final int priceKrw;
  private final Integer packQuantity;
  private final Integer unitPriceKrw;
  private final StockStatus stockStatus;
  private final LocalDate checkedOn;
}
