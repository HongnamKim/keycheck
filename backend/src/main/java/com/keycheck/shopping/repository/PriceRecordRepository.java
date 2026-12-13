package com.keycheck.shopping.repository;

import com.keycheck.shopping.domain.Offer;
import com.keycheck.shopping.domain.PriceRecord;
import com.keycheck.shopping.domain.PriceSource;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PriceRecordRepository extends JpaRepository<PriceRecord, Long> {
  Optional<PriceRecord> findByOfferAndCheckedOnAndSource(
      Offer offer, LocalDate checkedOn, PriceSource source);

  /** 판매 단위마다 확인 날짜가 가장 늦은 기록 하나. 같으면 id가 큰 것. */
  @Query(
      value =
          "SELECT DISTINCT ON (offer_id) * FROM shop_price"
              + " ORDER BY offer_id, checked_on DESC, id DESC",
      nativeQuery = true)
  List<PriceRecord> findLatestPerOffer();
}
