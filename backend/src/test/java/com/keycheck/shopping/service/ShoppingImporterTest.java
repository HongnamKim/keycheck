package com.keycheck.shopping.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.keycheck.TestcontainersConfiguration;
import com.keycheck.shopping.domain.Listing;
import com.keycheck.shopping.domain.PriceRecord;
import com.keycheck.shopping.domain.Product;
import com.keycheck.shopping.repository.ListingRepository;
import com.keycheck.shopping.repository.OfferRepository;
import com.keycheck.shopping.repository.PriceRecordRepository;
import com.keycheck.shopping.repository.ProductRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** 부품 가격 가져오기. 네 파일은 구조만 흉내 내 직접 쓴다. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ShoppingImporterTest {
  private static final String PRODUCT_HEADER = "상품 키,브랜드,이름,영문 이름,별칭,종류,저소음,자석축,합쳐진 곳\n";
  private static final String LISTING_HEADER = "판매글 id,몰,제목,상품 키,몰별 차이,여러 스위치\n";
  private static final String COLLECTION_HEADER =
      "product_id,seller_slug,channel,source_product_id,product_type,product_title,category_path,"
          + "sale_price_krw,regular_price_krw,pack_quantity,unit_price_krw,unit_price_source,"
          + "stock_status,product_url,observed_at_kst,observation_source,notes\n";
  private static final String COVERAGE_HEADER =
      "seller_slug,channel,observation_source,source_url,scope_checked,coverage_status,"
          + "consumables_count,housings_count,observed_date_kst,notes\n";

  private static final String MX2A = "cherry-mx2a-black,체리,MX2A 흑축,Cherry MX2A Black,\"사신흑, 흑축\",리니어,,,\n";
  private static final String OIL_KING = "gateron-oil-king,게이트론,오일킹,,,리니어,,,\n";
  private static final String WEB_1302 = "swagkey:official_web:1302";
  private static final String STORE_9524 = "swagkey:naver_smartstore:9524829384";
  private static final String GEON_77 = "geonworks:official_web:77";

  @Autowired private ShoppingImporter importer;
  @Autowired private ProductRepository productRepository;
  @Autowired private ListingRepository listingRepository;
  @Autowired private OfferRepository offerRepository;
  @Autowired private PriceRecordRepository priceRecordRepository;
  @Autowired private TransactionTemplate tx;
  @Autowired private JdbcTemplate jdbc;

  @TempDir private Path dir;

  @BeforeEach
  void 비운다() {
    jdbc.execute(
        "TRUNCATE shop_price, shop_offer, shop_click, shop_search, shop_listing, shop_product"
            + " RESTART IDENTITY CASCADE");
  }

  private void write(String name, String content) {
    try {
      Files.writeString(dir.resolve(name), content);
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  /** 수집 CSV의 스위치 한 줄 */
  private static String collected(String listingKey, int price, String observedOn) {
    String[] parts = listingKey.split(":");
    return listingKey + "," + parts[0] + "," + parts[1] + "," + parts[2] + ",switch,제목 " + parts[2]
        + ",Switches," + price + ",,,,,not_marked_sold_out,https://example.com/" + parts[2] + ","
        + observedOn + ",live_storefront,\n";
  }

  /** 수집 범위 CSV의 한 줄 */
  private static String coverage(String shop, String channel, String status) {
    return shop + "," + channel + ",live_storefront,https://example.com,all," + status
        + ",0,0,2026-12-12,\n";
  }

  /** 상품 둘, 판매글 셋(스웨그키 자사몰·스마트스토어, 지온웍스 자사몰). 스웨그키 자사몰과 지온웍스 자사몰은 다 봤다. */
  private void writeFirstWeek() {
    write("products.csv", PRODUCT_HEADER + MX2A + OIL_KING);
    write("listings.csv", LISTING_HEADER
        + WEB_1302 + ",스웨그키,제목 1302,cherry-mx2a-black,비윤활,\n"
        + STORE_9524 + ",스웨그키,제목 9524829384,cherry-mx2a-black,,\n"
        + GEON_77 + ",지온웍스,제목 77,gateron-oil-king,,\n");
    write("collection.csv", COLLECTION_HEADER
        + collected(WEB_1302, 110000, "2026-12-12")
        + collected(STORE_9524, 112000, "2026-12-12")
        + collected(GEON_77, 3500, "2026-12-12")
        + "swagkey:official_web:1400,swagkey,official_web,1400,stabilizer,스테빌라이저,Stabilizers,5000,,1,5000,"
        + "explicit_pack,not_marked_sold_out,https://example.com/1400,2026-12-12,live_storefront,\n");
    write("coverage.csv", COVERAGE_HEADER
        + coverage("swagkey", "official_web", "checked_listings")
        + coverage("swagkey", "naver_smartstore", "partial_store")
        + coverage("geonworks", "official_web", "checked_listings"));
  }

  private String productKeyOf(String listingKey) {
    return tx.execute(status -> {
      Product product = listingRepository.findByListingKey(listingKey).orElseThrow().getProduct();
      return product == null ? null : product.getProductKey();
    });
  }

  @Test
  @DisplayName("처음 가져오면 상품·판매글·판매 단위·가격을 만든다")
  void 처음_가져오기() {
    writeFirstWeek();

    ShoppingImportReport report = importer.importDir(dir);

    assertThat(report.getProductsCreated()).isEqualTo(2);
    assertThat(report.getListingsCreated()).isEqualTo(3);
    assertThat(report.getPricesAdded()).isEqualTo(3);
    assertThat(report.getUnmappedListings()).isZero();
    assertThat(offerRepository.count()).isEqualTo(3);
    assertThat(productKeyOf(WEB_1302)).isEqualTo("cherry-mx2a-black");
    assertThat(listingRepository.findByListingKey(WEB_1302)).get()
        .extracting(Listing::getVariantNote).isEqualTo("비윤활");
    assertThat(productRepository.findByProductKey("cherry-mx2a-black")).get().satisfies(p -> {
      assertThat(p.getAliases()).containsExactly("사신흑", "흑축");
      assertThat(p.getCreatedAt()).isNotNull();
      assertThat(p.getUpdatedAt()).isNotNull();
    });
  }

  @Test
  @DisplayName("같은 수집을 두 번 가져와도 가격 기록이 늘지 않는다")
  void 같은_수집을_두_번_가져와도_가격_기록이_늘지_않는다() {
    writeFirstWeek();
    importer.importDir(dir);

    ShoppingImportReport second = importer.importDir(dir);

    assertThat(priceRecordRepository.count()).isEqualTo(3);
    assertThat(offerRepository.count()).isEqualTo(3);
    assertThat(listingRepository.count()).isEqualTo(3);
    assertThat(productRepository.count()).isEqualTo(2);
    assertThat(second.getPricesReplaced()).isEqualTo(3);
    assertThat(second.getPricesAdded()).isZero();
    assertThat(second.getListingsCreated()).isZero();
    assertThat(second.getListingsUpdated()).isEqualTo(3);
    assertThat(second.getProductsCreated()).isZero();
    assertThat(second.getProductsUpdated()).isEqualTo(2);
  }

  @Test
  @DisplayName("다음 주 수집은 가격 기록을 더하고 최신 가격이 바뀐다")
  void 다음_주_수집은_기록을_더한다() {
    writeFirstWeek();
    importer.importDir(dir);
    write("collection.csv", COLLECTION_HEADER
        + collected(WEB_1302, 105000, "2026-12-19")
        + collected(STORE_9524, 112000, "2026-12-19")
        + collected(GEON_77, 3500, "2026-12-19"));

    ShoppingImportReport report = importer.importDir(dir);

    assertThat(report.getPricesAdded()).isEqualTo(3);
    assertThat(priceRecordRepository.count()).isEqualTo(6);
    assertThat(priceRecordRepository.findLatestPerOffer())
        .extracting(PriceRecord::getPriceKrw)
        .containsExactlyInAnyOrder(105000, 112000, 3500);
    assertThat(listingRepository.findByListingKey(WEB_1302)).get()
        .extracting(Listing::getLastSeenOn).hasToString("2026-12-19");
  }

  /** image_url 열이 있는 첫 주 판매글 셋의 수집 파일. 스마트스토어 판매글은 사진 주소가 비었다 */
  private void writeCollectionWithImages(String observedOn, String image1302, String image77) {
    write("collection.csv", COLLECTION_HEADER.replace("\n", ",image_url\n")
        + collected(WEB_1302, 110000, observedOn).replace("\n", "," + image1302 + "\n")
        + collected(STORE_9524, 112000, observedOn).replace("\n", ",\n")
        + collected(GEON_77, 3500, observedOn).replace("\n", "," + image77 + "\n"));
  }

  @Test
  @DisplayName("사진 주소를 판매글에 저장하고, 주소가 바뀌거나 비면 만든 사진을 지워 다시 만들게 한다")
  void 사진_주소() {
    writeFirstWeek();
    writeCollectionWithImages("2026-12-12", "https://img.example.com/a.jpg", "https://img.example.com/b.jpg");
    importer.importDir(dir);
    assertThat(listingRepository.findByListingKey(WEB_1302)).get()
        .extracting(Listing::getImageUrl).isEqualTo("https://img.example.com/a.jpg");
    assertThat(listingRepository.findByListingKey(STORE_9524)).get()
        .extracting(Listing::getImageUrl).isNull();
    // 사진을 만들었다고 치고, 실패 횟수도 남긴다
    jdbc.update("update shop_listing set image_key = 'shop/x.webp', image_failures = 2"
        + " where image_url is not null");

    writeCollectionWithImages("2026-12-19", "https://img.example.com/a.jpg", "https://img.example.com/c.jpg");
    importer.importDir(dir);

    // 같은 주소면 만든 사진을 그대로 쓴다
    assertThat(listingRepository.findByListingKey(WEB_1302)).get().satisfies(l -> {
      assertThat(l.getImageKey()).isEqualTo("shop/x.webp");
      assertThat(l.getImageFailures()).isEqualTo(2);
    });
    // 주소가 바뀌면 처음부터 다시 만든다
    assertThat(listingRepository.findByListingKey(GEON_77)).get().satisfies(l -> {
      assertThat(l.getImageUrl()).isEqualTo("https://img.example.com/c.jpg");
      assertThat(l.getImageKey()).isNull();
      assertThat(l.getImageFailures()).isZero();
    });

    writeCollectionWithImages("2026-12-26", "", "https://img.example.com/c.jpg");
    importer.importDir(dir);

    // 주소가 비면 사진이 빠진다
    assertThat(listingRepository.findByListingKey(WEB_1302)).get().satisfies(l -> {
      assertThat(l.getImageUrl()).isNull();
      assertThat(l.getImageKey()).isNull();
    });
  }

  @Test
  @DisplayName("시트에서 상품을 지우면 상품이 사라지고 판매글 묶음이 풀린다")
  void 시트에서_지운_상품() {
    writeFirstWeek();
    importer.importDir(dir);
    write("products.csv", PRODUCT_HEADER + MX2A);
    write("listings.csv", LISTING_HEADER
        + WEB_1302 + ",스웨그키,제목 1302,cherry-mx2a-black,비윤활,\n"
        + STORE_9524 + ",스웨그키,제목 9524829384,cherry-mx2a-black,,\n"
        + GEON_77 + ",지온웍스,제목 77,,,\n");

    ShoppingImportReport report = importer.importDir(dir);

    assertThat(report.getProductsDeleted()).isEqualTo(1);
    assertThat(report.getUnmappedListings()).isEqualTo(1);
    assertThat(productRepository.findByProductKey("gateron-oil-king")).isEmpty();
    assertThat(productKeyOf(GEON_77)).isNull();
    assertThat(productKeyOf(WEB_1302)).isEqualTo("cherry-mx2a-black");
  }

  @Test
  @DisplayName("다 본 몰·채널에서 이번 수집에 없는 판매글만 숨긴다")
  void 다_본_몰_채널만_숨긴다() {
    writeFirstWeek();
    importer.importDir(dir);
    // 2차: 1302와 9524829384가 빠지고 스웨그키 자사몰에 680이 새로 보인다. 스웨그키는 자사몰만 다 봤다.
    write("collection.csv", COLLECTION_HEADER
        + collected("swagkey:official_web:680", 2700, "2026-12-19")
        + collected(GEON_77, 3500, "2026-12-19"));

    ShoppingImportReport report = importer.importDir(dir);

    assertThat(report.getListingsHidden()).isEqualTo(1);
    assertThat(listingRepository.findByListingKey(WEB_1302)).get()
        .extracting(Listing::isHidden).isEqualTo(true);
    assertThat(listingRepository.findByListingKey(STORE_9524)).get()
        .extracting(Listing::isHidden).isEqualTo(false);
    assertThat(listingRepository.count()).isEqualTo(4);
    // 680은 시트에 아직 없어 묶이지 않았다
    assertThat(report.getUnmappedListings()).isEqualTo(1);
  }

  @Test
  @DisplayName("숨긴 판매글이 다시 수집에 보이면 숨김을 푼다")
  void 다시_보이면_숨김을_푼다() {
    writeFirstWeek();
    importer.importDir(dir);
    write("collection.csv", COLLECTION_HEADER
        + collected("swagkey:official_web:680", 2700, "2026-12-19")
        + collected(GEON_77, 3500, "2026-12-19"));
    importer.importDir(dir);
    writeFirstWeek();

    importer.importDir(dir);

    assertThat(listingRepository.findByListingKey(WEB_1302)).get()
        .extracting(Listing::isHidden).isEqualTo(false);
  }

  @Test
  @DisplayName("오류가 있으면 아무것도 쓰지 않는다")
  void 오류가_있으면_아무것도_쓰지_않는다() {
    writeFirstWeek();
    write("products.csv", PRODUCT_HEADER + MX2A + OIL_KING
        + "cherry-mx2a-black-v2,체리,MX2A 흑축,,,리니어,,,no-such-key\n");

    assertThatThrownBy(() -> importer.importDir(dir)).isInstanceOf(ShoppingFileException.class);
    assertThat(productRepository.count()).isZero();
    assertThat(listingRepository.count()).isZero();
  }

  @Test
  @DisplayName("수집한 적 없는 판매글을 시트가 가리키면 오류다")
  void 수집한_적_없는_판매글() {
    writeFirstWeek();
    write("listings.csv", LISTING_HEADER
        + WEB_1302 + ",스웨그키,제목 1302,cherry-mx2a-black,비윤활,\n"
        + ",,,,,\n"
        + "geonworks:naver_smartstore:1,지온웍스,제목 1,gateron-oil-king,,\n");

    assertThatThrownBy(() -> importer.importDir(dir))
        .isInstanceOfSatisfying(ShoppingFileException.class, e -> assertThat(e.getErrors())
            .containsExactly("listings.csv 4행: 수집한 적 없는 판매글"));
    assertThat(productRepository.count()).isZero();
    assertThat(listingRepository.count()).isZero();
    assertThat(priceRecordRepository.count()).isZero();
  }

  @Test
  @DisplayName("다 봤다는 몰·채널에 수집한 스위치가 하나도 없으면 오류다")
  void 다_봤다는_몰_채널에_스위치가_없으면_오류다() {
    writeFirstWeek();
    // 지온웍스 자사몰을 다 봤다고 했지만 수집 파일에서 그 줄이 빠졌다(스테빌라이저만 남았다)
    write("collection.csv", COLLECTION_HEADER
        + collected(WEB_1302, 110000, "2026-12-12")
        + collected(STORE_9524, 112000, "2026-12-12")
        + "geonworks:official_web:90,geonworks,official_web,90,stabilizer,스테빌라이저,Stabilizers,5000,,1,5000,"
        + "explicit_pack,not_marked_sold_out,https://example.com/90,2026-12-12,live_storefront,\n");
    write("listings.csv", LISTING_HEADER
        + WEB_1302 + ",스웨그키,제목 1302,cherry-mx2a-black,비윤활,\n");

    assertThatThrownBy(() -> importer.importDir(dir))
        .isInstanceOfSatisfying(ShoppingFileException.class, e -> assertThat(e.getErrors())
            .containsExactly("coverage.csv: geonworks official_web을 다 봤다고 했지만 수집에 스위치가 하나도 없다"));
    assertThat(productRepository.count()).isZero();
    assertThat(listingRepository.count()).isZero();
    assertThat(priceRecordRepository.count()).isZero();
  }

  @Test
  @DisplayName("시트 파일이 없으면 오류다")
  void 시트_파일이_없으면_오류다() {
    writeFirstWeek();
    dir.resolve("products.csv").toFile().delete();

    assertThatThrownBy(() -> importer.importDir(dir))
        .isInstanceOfSatisfying(ShoppingFileException.class, e -> assertThat(e.getErrors())
            .contains("products.csv가 없다"));
    assertThat(productRepository.count()).isZero();
    assertThat(listingRepository.count()).isZero();
    assertThat(priceRecordRepository.count()).isZero();
  }

  @Test
  @DisplayName("DB에 상품이 있는데 시트 상품이 비었으면 오류다")
  void 시트_상품이_비었으면_오류다() {
    writeFirstWeek();
    importer.importDir(dir);
    // 상품 탭은 머리글만 내려받았다. 판매글 탭은 그대로라 상품 키만 비운다(다른 검사에 걸리지 않게).
    write("products.csv", PRODUCT_HEADER);
    write("listings.csv", LISTING_HEADER
        + WEB_1302 + ",스웨그키,제목 1302,,,\n"
        + STORE_9524 + ",스웨그키,제목 9524829384,,,\n"
        + GEON_77 + ",지온웍스,제목 77,,,\n");

    assertThatThrownBy(() -> importer.importDir(dir))
        .isInstanceOfSatisfying(ShoppingFileException.class, e -> assertThat(e.getErrors())
            .containsExactly("products.csv에 상품이 하나도 없다. 시트 내보내기를 확인해야 한다"));
    assertThat(productRepository.count()).isEqualTo(2);
    assertThat(productKeyOf(WEB_1302)).isEqualTo("cherry-mx2a-black");
  }

  @Test
  @DisplayName("DB에 묶인 판매글이 있는데 시트 판매글이 비었으면 오류다")
  void 시트_판매글이_비었으면_오류다() {
    writeFirstWeek();
    importer.importDir(dir);
    write("listings.csv", LISTING_HEADER);

    assertThatThrownBy(() -> importer.importDir(dir))
        .isInstanceOfSatisfying(ShoppingFileException.class, e -> assertThat(e.getErrors())
            .containsExactly("listings.csv에 판매글이 하나도 없다. 시트 내보내기를 확인해야 한다"));
    assertThat(productKeyOf(WEB_1302)).isEqualTo("cherry-mx2a-black");
    assertThat(productKeyOf(GEON_77)).isEqualTo("gateron-oil-king");
  }
}
