package com.keycheck.shopping.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.keycheck.shopping.domain.Channel;
import com.keycheck.shopping.domain.Shop;
import com.keycheck.shopping.domain.StockStatus;
import com.keycheck.shopping.dto.OfferView;
import com.keycheck.shopping.dto.PriceKind;
import com.keycheck.shopping.dto.TilePrice;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PriceRulesTest {

  private static final LocalDate TODAY = LocalDate.parse("2026-12-27");
  private static final LocalDate FRESH = LocalDate.parse("2026-12-25");
  private static final LocalDate OLD = LocalDate.parse("2026-12-01");

  private OfferView offer(
      long id,
      Shop shop,
      Channel channel,
      int price,
      Integer pack,
      Integer unit,
      StockStatus stock,
      LocalDate checkedOn) {
    return new OfferView(
        id, shop, channel, "https://example.com/" + id, null, false, price, pack, unit, stock,
        checkedOn);
  }

  private OfferView on(long id, int price, Integer pack, Integer unit) {
    return offer(id, Shop.SWAGKEY, Channel.WEB, price, pack, unit, StockStatus.ON_SALE, FRESH);
  }

  @Test
  @DisplayName("확인한 지 14일까지는 오래되지 않았고 15일부터 오래됐다")
  void 오래된_가격_경계() {
    assertThat(PriceRules.STALE_DAYS).isEqualTo(14);
    assertThat(PriceRules.isStale(LocalDate.parse("2026-12-13"), TODAY)).isFalse();
    assertThat(PriceRules.isStale(LocalDate.parse("2026-12-12"), TODAY)).isTrue();
  }

  @Test
  @DisplayName("카드는 개당 가격 순, 수량 모름, 품절 순이다")
  void 카드_순서() {
    // 입력은 일부러 섞는다
    List<OfferView> offers =
        List.of(
            offer(7, Shop.SPM, Channel.WEB, 250, 1, 250, StockStatus.SOLD_OUT, FRESH),
            on(6, 270, null, null),
            on(4, 810, 3, 270),
            offer(2, Shop.SWAGKEY, Channel.WEB, 109800, 450, 244, StockStatus.ON_SALE, FRESH),
            on(5, 810, 3, 270),
            offer(1, Shop.GEONWORKS, Channel.SMARTSTORE, 109800, 450, 244, StockStatus.LOW_STOCK, FRESH),
            on(3, 810, 3, 270));

    assertThat(PriceRules.order(offers))
        .extracting(OfferView::getListingId)
        .containsExactly(1L, 2L, 3L, 4L, 5L, 6L, 7L);
  }

  @Test
  @DisplayName("오래된 가격도 제 군에 남는다")
  void 오래된_가격은_순서에_남는다() {
    List<OfferView> offers =
        List.of(
            on(2, 300, 1, 300),
            offer(1, Shop.SWAGKEY, Channel.WEB, 150, 1, 150, StockStatus.ON_SALE, OLD));

    assertThat(PriceRules.order(offers))
        .extracting(OfferView::getListingId)
        .containsExactly(1L, 2L);
  }

  @Test
  @DisplayName("품절 줄은 개당 가격 순이고 개당이 없으면 뒤에 온다")
  void 품절_순서() {
    List<OfferView> offers =
        List.of(
            offer(1, Shop.SWAGKEY, Channel.WEB, 100, null, null, StockStatus.SOLD_OUT, FRESH),
            offer(2, Shop.SWAGKEY, Channel.WEB, 500, 1, 500, StockStatus.SOLD_OUT, FRESH),
            offer(3, Shop.SWAGKEY, Channel.WEB, 300, 1, 300, StockStatus.SOLD_OUT, FRESH));

    assertThat(PriceRules.order(offers))
        .extracting(OfferView::getListingId)
        .containsExactly(3L, 2L, 1L);
  }

  @Test
  @DisplayName("최저 개당 가격은 오래된 가격과 품절을 빼고 고른다")
  void 최저_개당_가격() {
    List<OfferView> offers =
        List.of(
            offer(1, Shop.SWAGKEY, Channel.WEB, 150, 1, 150, StockStatus.ON_SALE, OLD),
            offer(2, Shop.SWAGKEY, Channel.WEB, 100, 1, 100, StockStatus.SOLD_OUT, FRESH),
            on(3, 244, 1, 244),
            on(4, 270, null, null));

    assertThat(PriceRules.lowestUnit(offers, TODAY)).isEqualTo(244);
  }

  @Test
  @DisplayName("최저 개당 가격이 될 줄이 없으면 null이다")
  void 최저_개당_가격_없음() {
    assertThat(PriceRules.lowestUnit(List.of(on(1, 270, null, null)), TODAY)).isNull();
  }

  @Test
  @DisplayName("타일 가격은 개당 있음, 개당 없음, 오래됨, 품절 순으로 정한다")
  void 타일_가격_상태() {
    TilePrice unit =
        PriceRules.tilePrice(List.of(on(2, 270, null, null), on(1, 109800, 450, 244)), TODAY);
    assertThat(unit.getKind()).isEqualTo(PriceKind.UNIT);
    assertThat(unit.getUnitPrice()).isEqualTo(244);
    assertThat(unit.getPackQuantity()).isEqualTo(450);

    TilePrice noUnit = PriceRules.tilePrice(List.of(on(1, 270, null, null)), TODAY);
    assertThat(noUnit.getKind()).isEqualTo(PriceKind.NO_UNIT);

    LocalDate dec1 = LocalDate.parse("2026-12-01");
    LocalDate nov20 = LocalDate.parse("2026-11-20");
    TilePrice stale =
        PriceRules.tilePrice(
            List.of(
                offer(1, Shop.SWAGKEY, Channel.WEB, 244, 1, 244, StockStatus.ON_SALE, nov20),
                offer(2, Shop.SPM, Channel.WEB, 300, null, null, StockStatus.LOW_STOCK, dec1)),
            TODAY);
    assertThat(stale.getKind()).isEqualTo(PriceKind.STALE);
    assertThat(stale.getLastCheckedOn()).isEqualTo(dec1);

    TilePrice soldOut =
        PriceRules.tilePrice(
            List.of(offer(1, Shop.SWAGKEY, Channel.WEB, 244, 1, 244, StockStatus.SOLD_OUT, FRESH)),
            TODAY);
    assertThat(soldOut.getKind()).isEqualTo(PriceKind.SOLD_OUT);
  }

  @Test
  @DisplayName("타일 가격은 상태마다 대표 판매 단위의 몰 표시 가격·개당 가격·묶음 수량을 준다")
  void 타일_대표_가격() {
    TilePrice unit =
        PriceRules.tilePrice(List.of(on(2, 270, null, null), on(1, 109800, 450, 244)), TODAY);
    assertThat(unit.getPrice()).isEqualTo(109800);

    // 개당 가격을 모르면 몰 표시 가격이 가장 싼 판매 단위
    TilePrice noUnit =
        PriceRules.tilePrice(List.of(on(1, 300, null, null), on(2, 270, null, null)), TODAY);
    assertThat(noUnit.getKind()).isEqualTo(PriceKind.NO_UNIT);
    assertThat(noUnit.getPrice()).isEqualTo(270);
    assertThat(noUnit.getUnitPrice()).isNull();
    assertThat(noUnit.getPackQuantity()).isNull();

    // 오래된 가격뿐이면 상세 맨 위 카드(판매 중, 개당 가격 있는 것 먼저)
    TilePrice stale =
        PriceRules.tilePrice(
            List.of(
                offer(1, Shop.SPM, Channel.WEB, 300, null, null, StockStatus.LOW_STOCK, OLD),
                offer(2, Shop.SWAGKEY, Channel.WEB, 2440, 10, 244, StockStatus.ON_SALE, OLD),
                offer(3, Shop.FUNKEYS, Channel.WEB, 100, 1, 100, StockStatus.SOLD_OUT, FRESH)),
            TODAY);
    assertThat(stale.getKind()).isEqualTo(PriceKind.STALE);
    assertThat(stale.getPrice()).isEqualTo(2440);
    assertThat(stale.getUnitPrice()).isEqualTo(244);
    assertThat(stale.getPackQuantity()).isEqualTo(10);

    // 모두 품절이면 상세 맨 위 카드(개당 가격 순, 개당 없으면 뒤)
    TilePrice soldOut =
        PriceRules.tilePrice(
            List.of(
                offer(1, Shop.SWAGKEY, Channel.WEB, 90, null, null, StockStatus.SOLD_OUT, FRESH),
                offer(2, Shop.SPM, Channel.WEB, 3500, 35, 100, StockStatus.SOLD_OUT, FRESH)),
            TODAY);
    assertThat(soldOut.getKind()).isEqualTo(PriceKind.SOLD_OUT);
    assertThat(soldOut.getPrice()).isEqualTo(3500);
    assertThat(soldOut.getUnitPrice()).isEqualTo(100);
    assertThat(soldOut.getPackQuantity()).isEqualTo(35);
  }

  @Test
  @DisplayName("판매 몰 수는 채널을 따로 세지 않는다")
  void 판매_몰_수() {
    List<OfferView> offers =
        List.of(
            offer(1, Shop.GEONWORKS, Channel.SMARTSTORE, 270, null, null, StockStatus.ON_SALE, FRESH),
            offer(2, Shop.GEONWORKS, Channel.WEB, 270, null, null, StockStatus.ON_SALE, FRESH),
            offer(3, Shop.SWAGKEY, Channel.WEB, 270, null, null, StockStatus.ON_SALE, FRESH));

    assertThat(PriceRules.shopCount(offers)).isEqualTo(2);
  }
}
