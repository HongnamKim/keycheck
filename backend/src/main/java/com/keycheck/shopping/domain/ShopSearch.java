package com.keycheck.shopping.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 검색어 기록 */
@Entity
@Getter
@Table(name = "shop_search")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShopSearch {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(length = 100)
  private String query;

  private int resultCount;

  private Instant searchedAt;

  public static ShopSearch create(String query, int resultCount, Instant searchedAt) {
    ShopSearch search = new ShopSearch();
    search.query = query;
    search.resultCount = resultCount;
    search.searchedAt = searchedAt;
    return search;
  }
}
