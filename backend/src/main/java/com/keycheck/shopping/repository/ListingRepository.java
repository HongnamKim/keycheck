package com.keycheck.shopping.repository;

import com.keycheck.shopping.domain.Listing;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface ListingRepository extends JpaRepository<Listing, Long> {
  Optional<Listing> findByListingKey(String listingKey);

  /**
   * 사진 축소본 대상. 상품에 묶이고 숨기지 않았으며, 사진 주소가 있고 아직 축소본이 없고 실패가 maxFailures번 미만인 판매글. 먼저 들어온
   * 판매글부터(상품 사진은 먼저 들어온 판매글의 것을 쓴다).
   */
  @Query(
      "select l from Listing l"
          + " where l.imageUrl is not null and l.imageKey is null"
          + " and l.imageFailures < :maxFailures"
          + " and l.hidden = false and l.product is not null"
          + " order by l.id")
  List<Listing> findImageTargets(int maxFailures, Limit limit);

  /** 이 사진 주소를 쓰는 판매글 모두에 축소본 객체 이름을 넣는다(같은 원본이라 결과가 같다). 다른 값은 그대로 둔다. */
  @Transactional
  @Modifying
  @Query("update Listing l set l.imageKey = :key where l.imageUrl = :imageUrl")
  void markImage(String imageUrl, String key);

  /** 축소본 실패 횟수를 하나 늘린다. 다른 값은 그대로 둔다. */
  @Transactional
  @Modifying
  @Query("update Listing l set l.imageFailures = l.imageFailures + 1 where l.id = :id")
  void incrementImageFailures(Long id);

  /** 시도 전에 incrementImageFailures로 센 실패를 되돌린다(사진 탓이 아닌 결과). 다른 값은 그대로 둔다. */
  @Transactional
  @Modifying
  @Query("update Listing l set l.imageFailures = l.imageFailures - 1 where l.id = :id")
  void decrementImageFailures(Long id);
}
