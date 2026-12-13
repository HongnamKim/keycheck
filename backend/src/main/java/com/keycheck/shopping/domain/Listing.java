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
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 몰에 올라온 상품 페이지 하나 */
@Entity
@Getter
@Table(name = "shop_listing")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Listing {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  /** 수집 CSV의 product_id */
  @Column(length = 200)
  private String listingKey;

  @Enumerated(EnumType.STRING)
  @Column(length = 30)
  private Shop shop;

  @Enumerated(EnumType.STRING)
  @Column(length = 20)
  private Channel channel;

  @Column(length = 100)
  private String sourceProductId;

  @Column(columnDefinition = "text")
  private String title;

  @Column(columnDefinition = "text")
  private String url;

  /** 연결된 상품. 짝짓지 못했으면 null */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "product_id")
  private Product product;

  @Column(length = 200)
  private String variantNote;

  private boolean multiSwitch;

  private LocalDate lastSeenOn;

  private boolean hidden;

  /** 몰의 대표 사진 주소. 없으면 null */
  @Column(columnDefinition = "text")
  private String imageUrl;

  /** R2에 올린 축소본 객체 이름. 아직 없으면 null */
  @Column(length = 100)
  private String imageKey;

  /** 축소본을 만들지 못한 횟수 */
  private int imageFailures;

  public static Listing create(
      String listingKey,
      Shop shop,
      Channel channel,
      String sourceProductId,
      String title,
      String url,
      LocalDate lastSeenOn) {
    Listing listing = new Listing();
    listing.listingKey = listingKey;
    listing.shop = shop;
    listing.channel = channel;
    listing.sourceProductId = sourceProductId;
    listing.title = title;
    listing.url = url;
    listing.lastSeenOn = lastSeenOn;
    return listing;
  }

  /** 수집에서 다시 보였을 때. 숨김도 푼다. */
  public void seen(String title, String url, LocalDate lastSeenOn) {
    this.title = title;
    this.url = url;
    this.lastSeenOn = lastSeenOn;
    this.hidden = false;
  }

  public void map(Product product, String variantNote, boolean multiSwitch) {
    this.product = product;
    this.variantNote = variantNote;
    this.multiSwitch = multiSwitch;
  }

  public void unmap() {
    this.product = null;
    this.variantNote = null;
    this.multiSwitch = false;
  }

  public void hide() {
    this.hidden = true;
  }

  /** 수집의 사진 주소로 바꾼다. 주소가 바뀌면(비는 것 포함) 만든 축소본과 실패 횟수를 지워 새 주소로 다시 만들게 한다. */
  public void updateImageUrl(String imageUrl) {
    if (Objects.equals(this.imageUrl, imageUrl)) {
      return;
    }
    this.imageUrl = imageUrl;
    this.imageKey = null;
    this.imageFailures = 0;
  }
}
