package com.keycheck.shopping.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.keycheck.TestcontainersConfiguration;
import com.keycheck.shopping.domain.Channel;
import com.keycheck.shopping.domain.Listing;
import com.keycheck.shopping.domain.Offer;
import com.keycheck.shopping.domain.PriceRecord;
import com.keycheck.shopping.domain.PriceSource;
import com.keycheck.shopping.domain.Shop;
import com.keycheck.shopping.domain.StockStatus;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class PriceRecordRepositoryTest {
  @Autowired private ListingRepository listingRepository;
  @Autowired private OfferRepository offerRepository;
  @Autowired private PriceRecordRepository priceRecordRepository;
  @Autowired private JdbcTemplate jdbc;

  @BeforeEach
  void 비운다() {
    jdbc.execute(
        "TRUNCATE shop_price, shop_offer, shop_click, shop_search, shop_listing, shop_product"
            + " RESTART IDENTITY CASCADE");
  }

  @Test
  @DisplayName("판매 단위마다 가장 늦게 확인한 가격 하나만 읽는다")
  void 판매_단위마다_최신_가격_하나() {
    Offer a = offer("swagkey-1", "");
    Offer b = offer("swagkey-2", "");
    price(a, LocalDate.of(2026, 12, 5), 3000);
    price(a, LocalDate.of(2026, 12, 12), 2700);
    price(b, LocalDate.of(2026, 12, 12), 110000);

    assertThat(priceRecordRepository.findLatestPerOffer())
        .extracting(PriceRecord::getPriceKrw)
        .containsExactlyInAnyOrder(2700, 110000);
  }

  private Offer offer(String key, String optionName) {
    Listing listing =
        listingRepository.save(
            Listing.create(
                key, Shop.SWAGKEY, Channel.WEB, key, "제목", "https://example.com/" + key,
                LocalDate.of(2026, 12, 12)));
    return offerRepository.save(Offer.create(listing, optionName));
  }

  private void price(Offer offer, LocalDate on, int price) {
    priceRecordRepository.save(
        PriceRecord.create(
            offer, on, PriceSource.AUTO, price, null, null, null, StockStatus.ON_SALE));
  }
}
