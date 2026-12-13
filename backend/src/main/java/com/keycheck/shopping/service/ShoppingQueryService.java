package com.keycheck.shopping.service;

import com.keycheck.shopping.domain.Product;
import com.keycheck.shopping.domain.Shop;
import com.keycheck.shopping.domain.SwitchType;
import com.keycheck.shopping.dto.OfferView;
import com.keycheck.shopping.dto.ShopFacetResponse;
import com.keycheck.shopping.dto.ShoppingListResponse;
import com.keycheck.shopping.dto.ShoppingSitemapItemResponse;
import com.keycheck.shopping.dto.SwitchDetailResponse;
import com.keycheck.shopping.dto.SwitchFilter;
import com.keycheck.shopping.dto.SwitchSort;
import com.keycheck.shopping.dto.SwitchTileResponse;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** 부품 가격 목록·상세·사이트맵 조회. 부를 때마다 카탈로그를 새로 읽는다(캐시는 프론트가 한다). */
@Service
@RequiredArgsConstructor
public class ShoppingQueryService {
  private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
  private static final int QUERY_MAX_LENGTH = 100;

  /** 브랜드 순: 브랜드(대소문자 무시), 같으면 이름, 그것도 같으면 id 순 */
  private static final Comparator<Product> BY_BRAND =
      Comparator.comparing(Product::getBrand, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(Product::getNameKo)
          .thenComparing(Product::getId);

  private final ShoppingCatalog catalog;
  private final Clock clock;

  /**
   * @param type all, linear, tactile, clicky
   * @param brand 고른 브랜드들. 비었으면 전체
   * @param shop 고른 몰 코드들. 비었으면 전체
   * @param sort brand, price, shops
   */
  public ShoppingListResponse getSwitches(
      String q,
      String type,
      boolean silent,
      boolean magnetic,
      boolean inStock,
      List<String> brand,
      List<String> shop,
      String sort) {
    SwitchFilter filter =
        new SwitchFilter(
            cleanQuery(q),
            parseType(type),
            silent,
            magnetic,
            inStock,
            brand.stream()
                .map(value -> value.strip().toLowerCase(Locale.ROOT))
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toSet()),
            shop.stream().map(ShoppingQueryService::parseShop).collect(Collectors.toSet()));
    SwitchSort switchSort = SwitchSort.byCode(sort).orElseThrow(() -> badValue(sort));
    CatalogSnapshot snapshot = catalog.load();
    LocalDate today = LocalDate.ofInstant(clock.instant(), SEOUL);

    List<Product> listed = listed(snapshot);
    List<SwitchTileResponse> items =
        listed.stream()
            .filter(product -> filter.matches(product, snapshot.offersOf(product)))
            .map(
                product ->
                    SwitchTileResponse.from(
                        product, snapshot.offersOf(product), snapshot.photoOf(product), today))
            .sorted(switchSort.getComparator())
            .toList();

    List<OfferView> listedOffers =
        listed.stream().flatMap(product -> snapshot.offersOf(product).stream()).toList();
    List<String> brands = listed.stream().map(Product::getBrand).distinct().sorted().toList();
    Set<Shop> sold = listedOffers.stream().map(OfferView::getShop).collect(Collectors.toSet());
    List<ShopFacetResponse> shops =
        Arrays.stream(Shop.values()).filter(sold::contains).map(ShopFacetResponse::from).toList();
    return new ShoppingListResponse(items, brands, shops, latestCheckedOn(listedOffers));
  }

  /** 합쳐진 키면 합쳐진 곳의 상품으로 답한다(한 번만 옮긴다). 보이는 판매 단위가 없어도 답한다. */
  public SwitchDetailResponse getSwitch(String key) {
    CatalogSnapshot snapshot = catalog.load();
    Product product = snapshot.getProducts().get(snapshot.getMergedInto().getOrDefault(key, key));
    if (product == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
    return SwitchDetailResponse.from(
        product,
        snapshot.offersOf(product),
        snapshot.photoOf(product),
        LocalDate.ofInstant(clock.instant(), SEOUL));
  }

  /** 목록에 나오는 상품을 브랜드 순으로 */
  public List<ShoppingSitemapItemResponse> getSitemap() {
    CatalogSnapshot snapshot = catalog.load();
    return listed(snapshot).stream()
        .map(
            product ->
                new ShoppingSitemapItemResponse(
                    product.getProductKey(), latestCheckedOn(snapshot.offersOf(product))))
        .toList();
  }

  /** 목록에 나오는 상품: 합쳐지지 않았고 보이는 판매 단위가 있는 상품, 브랜드 순 */
  private static List<Product> listed(CatalogSnapshot snapshot) {
    return snapshot.getProducts().values().stream()
        .filter(product -> !snapshot.offersOf(product).isEmpty())
        .sorted(BY_BRAND)
        .toList();
  }

  private static LocalDate latestCheckedOn(List<OfferView> offers) {
    return offers.stream().map(OfferView::getCheckedOn).max(Comparator.naturalOrder()).orElse(null);
  }

  /** 앞뒤 공백을 지우고 100자에서 자른다 */
  private static String cleanQuery(String q) {
    if (q == null) {
      return "";
    }
    String stripped = q.strip();
    return stripped.length() > QUERY_MAX_LENGTH
        ? stripped.substring(0, QUERY_MAX_LENGTH)
        : stripped;
  }

  /** @return null이면 모든 종류 */
  private static SwitchType parseType(String value) {
    if ("all".equals(value)) {
      return null;
    }
    return Arrays.stream(SwitchType.values())
        .filter(type -> type.name().toLowerCase(Locale.ROOT).equals(value))
        .findFirst()
        .orElseThrow(() -> badValue(value));
  }

  private static Shop parseShop(String value) {
    return Shop.byCode(value).orElseThrow(() -> badValue(value));
  }

  private static ResponseStatusException badValue(String value) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, "허용되지 않는 값: " + value);
  }
}
