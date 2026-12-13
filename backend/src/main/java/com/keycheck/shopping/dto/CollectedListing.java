package com.keycheck.shopping.dto;

import com.keycheck.shopping.domain.Channel;
import com.keycheck.shopping.domain.Shop;
import com.keycheck.shopping.domain.StockStatus;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import java.time.LocalDate;

@Getter
@RequiredArgsConstructor
public class CollectedListing {
  private final String listingKey;
  private final Shop shop;
  private final Channel channel;
  private final String sourceProductId;
  private final String title;
  private final String url;
  private final int priceKrw;
  private final Integer regularPriceKrw;
  private final Integer packQuantity;
  private final Integer unitPriceKrw;
  private final StockStatus stockStatus;
  private final LocalDate checkedOn;

  /** 몰의 대표 사진 주소. 없으면 null */
  private final String imageUrl;
}
