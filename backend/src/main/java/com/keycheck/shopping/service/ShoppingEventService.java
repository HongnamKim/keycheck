package com.keycheck.shopping.service;

import com.keycheck.shopping.domain.Listing;
import com.keycheck.shopping.domain.ShopClick;
import com.keycheck.shopping.domain.ShopSearch;
import com.keycheck.shopping.repository.ListingRepository;
import com.keycheck.shopping.repository.ShopClickRepository;
import com.keycheck.shopping.repository.ShopSearchRepository;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** 사러 가기 클릭과 검색어 기록 */
@Service
@RequiredArgsConstructor
public class ShoppingEventService {
  private static final int QUERY_MAX_LENGTH = 100;

  private final ListingRepository listingRepository;
  private final ShopClickRepository shopClickRepository;
  private final ShopSearchRepository shopSearchRepository;
  private final Clock clock;

  @Transactional
  public void recordClick(long listingId) {
    Listing listing =
        listingRepository
            .findById(listingId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    shopClickRepository.save(ShopClick.create(listing, Instant.now(clock)));
  }

  /** 검색어는 NUL 문자(Postgres가 받지 않는다)와 앞뒤 공백을 지우고 100자에서 자른다. */
  @Transactional
  public void recordSearch(String q, int results) {
    String query = q.replace("\u0000", "").strip();
    if (query.isEmpty() || results < 0) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }
    if (query.length() > QUERY_MAX_LENGTH) {
      query = query.substring(0, QUERY_MAX_LENGTH);
    }
    shopSearchRepository.save(ShopSearch.create(query, results, Instant.now(clock)));
  }
}
