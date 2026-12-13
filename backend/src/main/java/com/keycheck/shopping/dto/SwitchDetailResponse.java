package com.keycheck.shopping.dto;

import com.keycheck.shopping.domain.Product;
import com.keycheck.shopping.service.PriceRules;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 스위치 상세와 가격 비교 */
@Getter
@RequiredArgsConstructor
public class SwitchDetailResponse {

  /** 상품 키. 합쳐진 키로 불렀으면 합쳐진 곳의 키 */
  private final String key;

  private final String brand;
  private final String nameKo;

  /** 영문 이름. 없으면 null */
  private final String nameEn;

  private final List<String> aliases;

  /** LINEAR, TACTILE, CLICKY. 모르면 null */
  private final String switchType;

  private final boolean silent;
  private final boolean magnetic;

  /** 판매 몰 수 (채널은 따로 세지 않는다) */
  private final int shopCount;

  /** 품절 아니고 오래되지 않은 카드 중 가장 싼 개당 가격(원). 없으면 null */
  private final Integer lowestUnitPrice;

  /** 첫 최저 카드의 묶음 수량. 최저 카드가 없거나 수량을 모르면 null */
  private final Integer lowestPackQuantity;

  /** 최저 카드의 "몰 이름" 또는 "몰 이름 스마트스토어". 카드 순서, 중복 없이 */
  private final List<String> lowestShops;

  /** 판매 단위의 가장 늦은 확인 날짜. 판매 단위가 없으면 null */
  private final LocalDate checkedOn;

  /** 가격 카드. 개당 가격 낮은 순 → 개당 가격 모름 → 품절 */
  private final List<OfferResponse> offers;

  /** 상품 사진(가로 640px 이하 WebP) 주소. 없으면 null */
  private final String imageUrl;

  /** 사진을 가져온 몰 이름. 사진이 없으면 null */
  private final String imageShopLabel;

  /** @param photo 상품 사진. 없으면 null */
  public static SwitchDetailResponse from(
      Product product, List<OfferView> offers, ProductPhoto photo, LocalDate today) {
    Integer lowestUnit = PriceRules.lowestUnit(offers, today);
    List<OfferResponse> cards =
        PriceRules.order(offers).stream()
            .map(offer -> OfferResponse.from(offer, today, lowestUnit))
            .toList();
    List<OfferResponse> cheapest = cards.stream().filter(OfferResponse::isCheapest).toList();
    return new SwitchDetailResponse(
        product.getProductKey(),
        product.getBrand(),
        product.getNameKo(),
        product.getNameEn(),
        product.getAliases(),
        product.getSwitchType() == null ? null : product.getSwitchType().name(),
        product.isSilent(),
        product.isMagnetic(),
        PriceRules.shopCount(offers),
        lowestUnit,
        cheapest.isEmpty() ? null : cheapest.getFirst().getPackQuantity(),
        cheapest.stream()
            .map(
                card ->
                    card.getChannelLabel() == null
                        ? card.getShopLabel()
                        : card.getShopLabel() + " " + card.getChannelLabel())
            .distinct()
            .toList(),
        offers.stream().map(OfferView::getCheckedOn).max(Comparator.naturalOrder()).orElse(null),
        cards,
        photo == null ? null : photo.getUrl(),
        photo == null ? null : photo.getShop().getLabel());
  }
}
