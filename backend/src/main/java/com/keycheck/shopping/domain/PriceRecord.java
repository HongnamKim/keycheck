package com.keycheck.shopping.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 판매 단위의 날짜별 가격 기록 */
@Entity
@Getter
@Table(name = "shop_price")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PriceRecord {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "offer_id")
  private Offer offer;

  private LocalDate checkedOn;

  @Enumerated(EnumType.STRING)
  @Column(length = 20)
  private PriceSource source;

  private int priceKrw;

  private Integer regularPriceKrw;

  private Integer packQuantity;

  private Integer unitPriceKrw;

  @Enumerated(EnumType.STRING)
  @Column(length = 20)
  private StockStatus stockStatus;

  public static PriceRecord create(
      Offer offer,
      LocalDate checkedOn,
      PriceSource source,
      int priceKrw,
      Integer regularPriceKrw,
      Integer packQuantity,
      Integer unitPriceKrw,
      StockStatus stockStatus) {
    PriceRecord record = new PriceRecord();
    record.offer = offer;
    record.checkedOn = checkedOn;
    record.source = source;
    record.replace(priceKrw, regularPriceKrw, packQuantity, unitPriceKrw, stockStatus);
    return record;
  }

  /** 같은 날짜·출처의 기록을 새 값으로 바꾼다. */
  public void replace(
      int priceKrw,
      Integer regularPriceKrw,
      Integer packQuantity,
      Integer unitPriceKrw,
      StockStatus stockStatus) {
    this.priceKrw = priceKrw;
    this.regularPriceKrw = regularPriceKrw;
    this.packQuantity = packQuantity;
    this.unitPriceKrw = unitPriceKrw;
    this.stockStatus = stockStatus;
  }
}
