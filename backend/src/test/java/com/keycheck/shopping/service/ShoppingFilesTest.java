package com.keycheck.shopping.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.keycheck.shopping.domain.Channel;
import com.keycheck.shopping.domain.Shop;
import com.keycheck.shopping.domain.StockStatus;
import com.keycheck.shopping.domain.SwitchType;
import com.keycheck.shopping.dto.CollectedListing;
import com.keycheck.shopping.dto.ShoppingBundle;
import com.keycheck.shopping.dto.SheetData;
import com.keycheck.shopping.dto.SheetProduct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ShoppingFilesTest {

  private static final String PRODUCT_HEADER = "상품 키,브랜드,이름,영문 이름,별칭,종류,저소음,자석축,합쳐진 곳\n";
  private static final String LISTING_HEADER = "판매글 id,몰,제목,상품 키,몰별 차이,여러 스위치\n";
  private static final String COLLECTION_HEADER = "product_id,seller_slug,channel,source_product_id,product_type,"
      + "product_title,category_path,sale_price_krw,regular_price_krw,pack_quantity,unit_price_krw,"
      + "unit_price_source,stock_status,product_url,observed_at_kst,observation_source,notes\n";
  private static final String COVERAGE_HEADER = "seller_slug,channel,observation_source,source_url,scope_checked,"
      + "coverage_status,consumables_count,housings_count,observed_date_kst,notes\n";

  @TempDir
  Path dir;

  private void write(String name, String content) {
    try {
      Files.writeString(dir.resolve(name), content);
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  private void writeValid() {
    write("products.csv", PRODUCT_HEADER
        + "cherry-mx2a-black,체리,MX2A 흑축,Cherry MX2A Black,\"사신흑, 흑축\",리니어,,,\n");
    write("listings.csv", LISTING_HEADER
        + "swagkey:official_web:1302,스웨그키,Cherry MX2A,cherry-mx2a-black,비윤활,\n");
    write("collection.csv", COLLECTION_HEADER
        + "swagkey:official_web:1302,swagkey,official_web,1302,switch,Cherry MX2A 비윤활 흑축 키보드 스위치 - 450개 벌크,"
        + "Switches,110000,,450,244.444444,explicit_pack,low_stock,https://www.swagkey.kr/21/?idx=1302,2026-12-12,"
        + "live_storefront,메모\n"
        + "swagkey:official_web:1400,swagkey,official_web,1400,stabilizer,스테빌라이저,Stabilizers,5000,,1,5000,"
        + "explicit_pack,not_marked_sold_out,https://www.swagkey.kr/21/?idx=1400,2026-12-12,live_storefront,\n");
    write("coverage.csv", COVERAGE_HEADER
        + "swagkey,official_web,live_storefront,https://www.swagkey.kr,all,checked_listings,1,2,2026-12-12,\n"
        + "swagkey,naver_smartstore,live_storefront,https://smartstore.naver.com/x,all,partial_store,0,0,2026-12-12,\n");
  }

  @Test
  @DisplayName("네 파일을 읽어 번들로 바꾼다")
  void 네_파일을_읽는다() {
    writeValid();

    ShoppingBundle bundle = ShoppingFiles.read(dir);

    assertThat(bundle.getProducts()).singleElement().satisfies(p -> {
      assertThat(p.getAliases()).containsExactly("사신흑", "흑축");
      assertThat(p.getSwitchType()).isEqualTo(SwitchType.LINEAR);
      assertThat(p.getNameEn()).isEqualTo("Cherry MX2A Black");
      assertThat(p.getMergedInto()).isNull();
    });
    assertThat(bundle.getListings()).singleElement().satisfies(l -> {
      assertThat(l.getProductKey()).isEqualTo("cherry-mx2a-black");
      assertThat(l.getVariantNote()).isEqualTo("비윤활");
      assertThat(l.isMultiSwitch()).isFalse();
    });
    assertThat(bundle.getCollected()).singleElement().satisfies(c -> {
      assertThat(c.getListingKey()).isEqualTo("swagkey:official_web:1302");
      assertThat(c.getShop()).isEqualTo(Shop.SWAGKEY);
      assertThat(c.getChannel()).isEqualTo(Channel.WEB);
      assertThat(c.getTitle()).isEqualTo("Cherry MX2A 비윤활 흑축 키보드 스위치 - 450개 벌크");
      assertThat(c.getUrl()).isEqualTo("https://www.swagkey.kr/21/?idx=1302");
      assertThat(c.getPriceKrw()).isEqualTo(110000);
      assertThat(c.getRegularPriceKrw()).isNull();
      assertThat(c.getUnitPriceKrw()).isEqualTo(244);
      assertThat(c.getPackQuantity()).isEqualTo(450);
      assertThat(c.getStockStatus()).isEqualTo(StockStatus.LOW_STOCK);
      assertThat(c.getCheckedOn()).hasToString("2026-12-12");
    });
    assertThat(bundle.getFullyChecked()).containsOnlyKeys(Shop.SWAGKEY);
    assertThat(bundle.getFullyChecked().get(Shop.SWAGKEY)).containsExactly(Channel.WEB);
  }

  @Test
  @DisplayName("시트 CSV의 빈 줄과 공백과 BOM을 무시한다")
  void 시트_CSV의_빈_줄과_공백과_BOM을_무시한다() {
    writeValid();
    write("products.csv", "﻿" + PRODUCT_HEADER
        + " cherry-mx2a-black , 체리 , MX2A 흑축 ,,,,,,\n,,,,,,,,\n,,,,,,,,\n");

    assertThat(ShoppingFiles.read(dir).getProducts()).singleElement()
        .extracting(SheetProduct::getKey).isEqualTo("cherry-mx2a-black");
  }

  @Test
  @DisplayName("시트 파일이 없으면 빈 시트로 본다")
  void 시트_파일이_없으면_빈_시트() {
    writeValid();
    dir.resolve("products.csv").toFile().delete();
    dir.resolve("listings.csv").toFile().delete();

    SheetData sheet = ShoppingFiles.readSheet(dir);

    assertThat(sheet.getProducts()).isEmpty();
    assertThat(sheet.getListings()).isEmpty();
  }

  @Test
  @DisplayName("가져오기용으로 읽을 때는 시트 파일이 없으면 오류다")
  void 가져오기용으로_읽을_때는_시트_파일이_없으면_오류다() {
    writeValid();
    dir.resolve("products.csv").toFile().delete();
    dir.resolve("listings.csv").toFile().delete();

    assertThatThrownBy(() -> ShoppingFiles.read(dir))
        .isInstanceOfSatisfying(ShoppingFileException.class, e -> assertThat(e.getErrors())
            .containsExactly("products.csv가 없다", "listings.csv가 없다"));
  }

  @Test
  @DisplayName("수집 파일이 없으면 오류다")
  void 수집_파일이_없으면_오류다() {
    assertThatThrownBy(() -> ShoppingFiles.read(dir))
        .isInstanceOfSatisfying(ShoppingFileException.class, e -> assertThat(e.getErrors())
            .anyMatch(m -> m.contains("collection.csv"))
            .anyMatch(m -> m.contains("coverage.csv")));
  }

  @Test
  @DisplayName("합쳐진 곳이 잘못되면 오류다")
  void 합쳐진_곳이_잘못되면_오류다() {
    writeValid();
    write("products.csv", PRODUCT_HEADER
        + "a,브랜드,이름,,,,,,a\n"
        + "b,브랜드,이름,,,,,,zzz\n"
        + "c,브랜드,이름,,,,,,d\n"
        + "d,브랜드,이름,,,,,,e\n"
        + "e,브랜드,이름,,,,,,\n");
    write("listings.csv", LISTING_HEADER);

    assertThatThrownBy(() -> ShoppingFiles.read(dir))
        .isInstanceOfSatisfying(ShoppingFileException.class, e -> assertThat(e.getErrors())
            .anyMatch(m -> m.startsWith("products.csv 2행"))
            .anyMatch(m -> m.startsWith("products.csv 3행"))
            .anyMatch(m -> m.startsWith("products.csv 4행"))
            .noneMatch(m -> m.startsWith("products.csv 5행"))
            .noneMatch(m -> m.startsWith("products.csv 6행")));
  }

  @Test
  @DisplayName("합쳐진 상품이나 없는 키를 가리키는 판매글은 오류다")
  void 판매글이_합쳐진_상품을_가리키면_오류다() {
    writeValid();
    write("products.csv", PRODUCT_HEADER
        + "a,브랜드,이름,,,,,,b\n"
        + "b,브랜드,이름,,,,,,\n");
    write("listings.csv", LISTING_HEADER
        + "swagkey:official_web:1,스웨그키,t,a,,\n"
        + "swagkey:official_web:1,스웨그키,t,b,,\n"
        + "swagkey:official_web:2,스웨그키,t,,,X\n");

    assertThatThrownBy(() -> ShoppingFiles.read(dir))
        .isInstanceOfSatisfying(ShoppingFileException.class, e -> assertThat(e.getErrors())
            .anyMatch(m -> m.startsWith("listings.csv 2행"))
            .anyMatch(m -> m.startsWith("listings.csv 3행"))
            .anyMatch(m -> m.startsWith("listings.csv 4행"))
            .hasSize(3));
  }

  @Test
  @DisplayName("잘못된 값을 행 번호와 함께 모두 알려 준다")
  void 잘못된_값을_모두_알려_준다() {
    write("products.csv", PRODUCT_HEADER
        + "Cherry MX,체리,MX2A,,,선형,,,\n");
    write("listings.csv", LISTING_HEADER
        + "swagkey:official_web:1302,스웨그키,t,no-such-key,,\n");
    write("collection.csv", COLLECTION_HEADER
        + "nowhere:official_web:1,nowhere,official_web,1,switch,t,Switches,110000,,,,,not_marked_sold_out,"
        + "https://example.com/1,2026-12-12,o,\n"
        + "swagkey:official_web:2,swagkey,official_web,2,switch,t,Switches,0,,,,,not_marked_sold_out,"
        + "https://example.com/2,12/12,o,\n");
    write("coverage.csv", COVERAGE_HEADER);

    assertThatThrownBy(() -> ShoppingFiles.read(dir))
        .isInstanceOfSatisfying(ShoppingFileException.class, e -> {
          assertThat(e.getErrors()).hasSize(6);
          assertThat(e.getErrors()).allMatch(m -> m.matches("^\\w+\\.csv \\d+행: .+"));
          assertThat(e.getErrors()).anyMatch(m -> m.startsWith("products.csv 2행"));
          assertThat(e.getErrors()).anyMatch(m -> m.startsWith("listings.csv 2행"));
          assertThat(e.getErrors()).anyMatch(m -> m.startsWith("collection.csv 2행"));
          assertThat(e.getErrors()).anyMatch(m -> m.startsWith("collection.csv 3행"));
        });
  }

  @Test
  @DisplayName("중간의 빈 줄도 센 행 번호로 오류를 알려 준다")
  void 중간의_빈_줄도_센_행_번호로_오류를_알려_준다() {
    writeValid();
    write("products.csv", PRODUCT_HEADER
        + "good-one,체리,이름,,,,,,\n"
        + ",,,,,,,,\n"
        + "Bad Key,체리,이름,,,,,,\n");
    write("listings.csv", LISTING_HEADER);

    assertThatThrownBy(() -> ShoppingFiles.read(dir))
        .isInstanceOfSatisfying(ShoppingFileException.class, e -> assertThat(e.getErrors())
            .singleElement().satisfies(m -> assertThat(m).startsWith("products.csv 4행")));
  }

  @Test
  @DisplayName("수집 범위의 알 수 없는 몰은 오류다")
  void 수집_범위의_알_수_없는_몰은_오류다() {
    writeValid();
    write("coverage.csv", COVERAGE_HEADER
        + "nowhere,official_web,o,u,all,checked_listings,0,0,2026-12-12,\n");

    assertThatThrownBy(() -> ShoppingFiles.read(dir))
        .isInstanceOfSatisfying(ShoppingFileException.class, e -> assertThat(e.getErrors())
            .singleElement().satisfies(m -> assertThat(m).startsWith("coverage.csv 2행")));
  }

  @Test
  @DisplayName("수집 범위에 같은 몰·채널이 두 번 나오면 오류다")
  void 수집_범위에_같은_몰_채널이_두_번_나오면_오류다() {
    writeValid();
    write("coverage.csv", COVERAGE_HEADER
        + "swagkey,official_web,o,u,all,partial_store,0,0,2026-12-12,\n"
        + "swagkey,official_web,o,u,all,checked_listings,0,0,2026-12-12,\n");

    assertThatThrownBy(() -> ShoppingFiles.read(dir))
        .isInstanceOfSatisfying(ShoppingFileException.class, e -> assertThat(e.getErrors())
            .containsExactly("coverage.csv 3행: 몰·채널이 겹친다: swagkey official_web"));
  }

  private void writeOneSwitch(String title, String unitPrice, String url) {
    write("collection.csv", COLLECTION_HEADER
        + "swagkey:official_web:1302,swagkey,official_web,1302,switch," + title + ",Switches,110000,,450,"
        + unitPrice + ",explicit_pack,low_stock," + url + ",2026-12-12,live_storefront,\n");
  }

  @ParameterizedTest
  @ValueSource(strings = {"https://example.com/a b", "https://example.com/p?x=a|b", "https://example.com/p?x=%zz",
      "https://geonworks.kr/product/체리-mx1a", "javascript:alert(1)", "example.com/x"})
  @DisplayName("몰로 내보낼 수 없는 product_url은 오류다")
  void 몰로_내보낼_수_없는_주소는_오류다(String url) {
    writeValid();
    writeOneSwitch("Cherry MX2A", "244", url);

    assertThatThrownBy(() -> ShoppingFiles.read(dir))
        .isInstanceOfSatisfying(ShoppingFileException.class, e -> assertThat(e.getErrors())
            .containsExactly("collection.csv 2행: product_url은 http(s) 절대 주소여야 한다: " + url));
  }

  @Test
  @DisplayName("이미 퍼센트 인코딩한 한글 주소는 받는다")
  void 퍼센트_인코딩한_한글_주소는_받는다() {
    writeValid();
    writeOneSwitch("Cherry MX2A", "244", "https://geonworks.kr/product/%EC%B2%B4%EB%A6%AC-mx1a");

    assertThat(ShoppingFiles.read(dir).getCollected()).singleElement()
        .extracting(CollectedListing::getUrl).isEqualTo("https://geonworks.kr/product/%EC%B2%B4%EB%A6%AC-mx1a");
  }

  @Test
  @DisplayName("product_title이 비면 오류다")
  void 제목이_비면_오류다() {
    writeValid();
    writeOneSwitch("", "244", "https://www.swagkey.kr/21/?idx=1302");

    assertThatThrownBy(() -> ShoppingFiles.read(dir))
        .isInstanceOfSatisfying(ShoppingFileException.class, e -> assertThat(e.getErrors())
            .containsExactly("collection.csv 2행: product_title이 비었다"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"0.4", "0"})
  @DisplayName("반올림해 0원이 되는 개당 가격은 오류다")
  void 반올림해_0원이_되는_개당_가격은_오류다(String unitPrice) {
    writeValid();
    writeOneSwitch("Cherry MX2A", unitPrice, "https://www.swagkey.kr/21/?idx=1302");

    assertThatThrownBy(() -> ShoppingFiles.read(dir))
        .isInstanceOfSatisfying(ShoppingFileException.class, e -> assertThat(e.getErrors())
            .containsExactly("collection.csv 2행: unit_price_krw는 반올림해 1 이상인 수여야 한다: " + unitPrice));
  }

  /** image_url 열이 있는 수집 파일. 스위치 한 줄 */
  private void writeOneSwitchWithImage(String imageUrl) {
    write("collection.csv", COLLECTION_HEADER.replace("\n", ",image_url\n")
        + "swagkey:official_web:1302,swagkey,official_web,1302,switch,Cherry MX2A,Switches,110000,,450,"
        + "244,explicit_pack,low_stock,https://www.swagkey.kr/21/?idx=1302,2026-12-12,live_storefront,,"
        + imageUrl + "\n");
  }

  @Test
  @DisplayName("image_url은 판매글의 사진 주소다")
  void 사진_주소를_읽는다() {
    writeValid();
    writeOneSwitchWithImage("https://cdn-optimized.imweb.me/upload/S1/a.jpg?w=800");

    assertThat(ShoppingFiles.read(dir).getCollected()).singleElement()
        .extracting(CollectedListing::getImageUrl)
        .isEqualTo("https://cdn-optimized.imweb.me/upload/S1/a.jpg?w=800");
  }

  @Test
  @DisplayName("image_url이 비었거나 열이 없으면 사진이 없다")
  void 사진_주소가_없으면_null이다() {
    writeValid();
    assertThat(ShoppingFiles.read(dir).getCollected()).singleElement()
        .extracting(CollectedListing::getImageUrl).isNull();

    writeOneSwitchWithImage("");
    assertThat(ShoppingFiles.read(dir).getCollected()).singleElement()
        .extracting(CollectedListing::getImageUrl).isNull();
  }

  @ParameterizedTest
  @ValueSource(strings = {"shop-phinf.pstatic.net/a.jpg", "javascript:alert(1)", "https://example.com/a b",
      "ftp://example.com/a.jpg"})
  @DisplayName("http(s) 절대 주소가 아닌 image_url은 오류다")
  void 잘못된_사진_주소는_오류다(String imageUrl) {
    writeValid();
    writeOneSwitchWithImage(imageUrl);

    assertThatThrownBy(() -> ShoppingFiles.read(dir))
        .isInstanceOfSatisfying(ShoppingFileException.class, e -> assertThat(e.getErrors())
            .containsExactly("collection.csv 2행: image_url은 http(s) 절대 주소여야 한다: " + imageUrl));
  }

  @Test
  @DisplayName("CsvTable로 쓴 파일을 다시 읽는다")
  void CsvTable로_쓴_파일을_다시_읽는다() {
    Path file = dir.resolve("out.csv");

    CsvTable.write(file, List.of("a", "b"), List.of(List.of("x, y", "한글"), List.of("", "say \"hi\"")));

    assertThat(CsvTable.read(file)).containsExactly(
        java.util.Map.of("a", "x, y", "b", "한글"),
        java.util.Map.of("a", "", "b", "say \"hi\""));
  }
}
