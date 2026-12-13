package com.keycheck.shopping.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 판매 단위. 페이지의 옵션 하나이고, 옵션이 없으면 옵션 이름이 빈 문자열이다. */
@Entity
@Getter
@Table(name = "shop_offer")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Offer {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "listing_id")
  private Listing listing;

  @Column(length = 200)
  private String optionName;

  public static Offer create(Listing listing, String optionName) {
    Offer offer = new Offer();
    offer.listing = listing;
    offer.optionName = optionName;
    return offer;
  }
}
