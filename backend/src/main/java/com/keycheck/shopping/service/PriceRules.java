package com.keycheck.shopping.service;

import com.keycheck.shopping.domain.StockStatus;
import com.keycheck.shopping.dto.OfferView;
import com.keycheck.shopping.dto.PriceKind;
import com.keycheck.shopping.dto.TilePrice;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** 가격 순서와 타일 가격을 정하는 규칙 */
public final class PriceRules {

  public static final int STALE_DAYS = 14;

  private static final Comparator<OfferView> ON_SALE_WITH_UNIT =
      Comparator.comparing(OfferView::getUnitPriceKrw)
          .thenComparingInt(OfferView::getPriceKrw)
          .thenComparingLong(OfferView::getListingId);
  private static final Comparator<OfferView> ON_SALE_NO_UNIT =
      Comparator.comparingInt(OfferView::getPriceKrw).thenComparingLong(OfferView::getListingId);
  private static final Comparator<OfferView> SOLD_OUT =
      Comparator.comparing(
              OfferView::getUnitPriceKrw, Comparator.nullsLast(Comparator.<Integer>naturalOrder()))
          .thenComparingInt(OfferView::getPriceKrw)
          .thenComparingLong(OfferView::getListingId);

  private PriceRules() {}

  public static boolean isStale(LocalDate checkedOn, LocalDate today) {
    return checkedOn.isBefore(today.minusDays(STALE_DAYS));
  }

  public static List<OfferView> order(List<OfferView> offers) {
    return offers.stream().sorted(groupComparator()).toList();
  }

  public static Integer lowestUnit(List<OfferView> offers, LocalDate today) {
    return offers.stream()
        .filter(offer -> isOnSale(offer) && offer.getUnitPriceKrw() != null)
        .filter(offer -> !isStale(offer.getCheckedOn(), today))
        .map(OfferView::getUnitPriceKrw)
        .min(Comparator.naturalOrder())
        .orElse(null);
  }

  /**
   * 상태와 대표 판매 단위: UNIT은 최신 판매 중 개당 가격이 가장 싼 것, NO_UNIT은 최신 판매 중 몰 표시 가격이 가장 싼 것, STALE과
   * SOLD_OUT은 상세 맨 위 카드(판매 중이 있으면 그중 첫 카드)다.
   */
  public static TilePrice tilePrice(List<OfferView> offers, LocalDate today) {
    List<OfferView> ordered = order(offers);
    List<OfferView> fresh =
        ordered.stream()
            .filter(offer -> isOnSale(offer) && !isStale(offer.getCheckedOn(), today))
            .toList();
    Optional<OfferView> withUnit =
        fresh.stream().filter(offer -> offer.getUnitPriceKrw() != null).findFirst();
    if (withUnit.isPresent()) {
      return tilePrice(PriceKind.UNIT, withUnit.get(), null);
    }
    if (!fresh.isEmpty()) {
      return tilePrice(PriceKind.NO_UNIT, fresh.getFirst(), null);
    }
    Optional<OfferView> onSale = ordered.stream().filter(PriceRules::isOnSale).findFirst();
    if (onSale.isPresent()) {
      LocalDate latest =
          offers.stream()
              .filter(PriceRules::isOnSale)
              .map(OfferView::getCheckedOn)
              .max(Comparator.naturalOrder())
              .orElseThrow();
      return tilePrice(PriceKind.STALE, onSale.get(), latest);
    }
    if (!ordered.isEmpty()) {
      return tilePrice(PriceKind.SOLD_OUT, ordered.getFirst(), null);
    }
    return new TilePrice(PriceKind.SOLD_OUT, null, null, null, null);
  }

  private static TilePrice tilePrice(PriceKind kind, OfferView offer, LocalDate lastCheckedOn) {
    return new TilePrice(
        kind, offer.getUnitPriceKrw(), offer.getPackQuantity(), offer.getPriceKrw(), lastCheckedOn);
  }

  public static int shopCount(List<OfferView> offers) {
    return (int) offers.stream().map(OfferView::getShop).distinct().count();
  }

  private static boolean isOnSale(OfferView offer) {
    return offer.getStockStatus() != StockStatus.SOLD_OUT;
  }

  private static int group(OfferView offer) {
    if (!isOnSale(offer)) {
      return 2;
    }
    return offer.getUnitPriceKrw() != null ? 0 : 1;
  }

  private static Comparator<OfferView> groupComparator() {
    return (a, b) -> {
      int byGroup = Integer.compare(group(a), group(b));
      if (byGroup != 0) {
        return byGroup;
      }
      return switch (group(a)) {
        case 0 -> ON_SALE_WITH_UNIT.compare(a, b);
        case 1 -> ON_SALE_NO_UNIT.compare(a, b);
        default -> SOLD_OUT.compare(a, b);
      };
    };
  }
}
