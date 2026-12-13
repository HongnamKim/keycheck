package com.keycheck.shopping.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 몰로 나가는 클릭 기록 */
@Entity
@Getter
@Table(name = "shop_click")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShopClick {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "listing_id")
  private Listing listing;

  private Instant clickedAt;

  public static ShopClick create(Listing listing, Instant clickedAt) {
    ShopClick click = new ShopClick();
    click.listing = listing;
    click.clickedAt = clickedAt;
    return click;
  }
}
