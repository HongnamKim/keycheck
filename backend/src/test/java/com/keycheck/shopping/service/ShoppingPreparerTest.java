package com.keycheck.shopping.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.keycheck.shopping.domain.SwitchType;
import com.keycheck.shopping.dto.ListingMatch;
import com.keycheck.shopping.dto.MatchResult;
import com.keycheck.shopping.dto.NewListing;
import com.keycheck.shopping.dto.PrepareReport;
import com.keycheck.shopping.dto.SheetData;
import com.keycheck.shopping.dto.SheetProduct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 부품 가격 준비. 매처는 가짜 람다이고 파일은 구조만 흉내 내 직접 쓴다. */
class ShoppingPreparerTest {
  private static final String PRODUCT_HEADER = "상품 키,브랜드,이름,영문 이름,별칭,종류,저소음,자석축,합쳐진 곳\n";
  private static final String LISTING_HEADER = "판매글 id,몰,제목,상품 키,몰별 차이,여러 스위치\n";
  private static final String COLLECTION_HEADER = "product_id,seller_slug,channel,source_product_id,product_type,"
      + "product_title,category_path,sale_price_krw,regular_price_krw,pack_quantity,unit_price_krw,"
      + "unit_price_source,stock_status,product_url,observed_at_kst,observation_source,notes\n";

  private static final String MX2A = "cherry-mx2a-black,체리,MX2A 흑축,Cherry MX2A Black,사신흑,리니어,,,\n";

  @TempDir
  Path dir;

  /** 매처가 받은 known (호출 순서대로) */
  private final List<List<SheetProduct>> knowns = new ArrayList<>();
  /** 매처가 받은 판매글 (호출 순서대로) */
  private final List<List<NewListing>> calls = new ArrayList<>();

  private ShoppingPreparer preparer(BiFunction<List<SheetProduct>, List<NewListing>, MatchResult> answer) {
    return new ShoppingPreparer((known, listings) -> {
      knowns.add(known);
      calls.add(listings);
      return answer.apply(known, listings);
    });
  }

  private void write(String name, String content) {
    try {
      Files.writeString(dir.resolve(name), content);
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  /** 스웨그키 자사몰의 스위치 수집 줄 */
  private static String collected(String sourceId, String title) {
    return "swagkey:official_web:" + sourceId + ",swagkey,official_web," + sourceId + ",switch," + title
        + ",Switches,110000,,450,244.444444,explicit_pack,low_stock,https://www.swagkey.kr/21/?idx=" + sourceId
        + ",2026-12-12,live_storefront,\n";
  }

  private static SheetProduct product(String key) {
    return new SheetProduct(key, "게이트론", "오일킹", "Gateron Oil King", List.of("Oil King", "오킹"),
        SwitchType.LINEAR, false, false, null);
  }

  private static ListingMatch match(String listingKey, String productKey) {
    return new ListingMatch(listingKey, productKey, null, false);
  }

  private List<Map<String, String>> newListings() {
    return CsvTable.read(dir.resolve("new-listings.csv"));
  }

  private List<Map<String, String>> newProducts() {
    return CsvTable.read(dir.resolve("new-products.csv"));
  }

  @Test
  @DisplayName("시트에 없는 판매글만 매처에 보내고 두 파일을 쓴다")
  void 새_판매글만() {
    write("products.csv", PRODUCT_HEADER + MX2A);
    write("listings.csv", LISTING_HEADER + "swagkey:official_web:1302,스웨그키,Cherry MX2A,cherry-mx2a-black,비윤활,\n");
    write("collection.csv", COLLECTION_HEADER
        + collected("1302", "Cherry MX2A 비윤활 흑축 키보드 스위치 - 450개 벌크")
        + collected("680", "체리 MX2A 흑축 공장윤활 110개")
        + "swagkey:official_web:1400,swagkey,official_web,1400,stabilizer,스테빌라이저,Stabilizers,5000,,1,5000,"
        + "explicit_pack,not_marked_sold_out,https://www.swagkey.kr/21/?idx=1400,2026-12-12,live_storefront,\n");

    PrepareReport report = preparer((known, listings) -> new MatchResult(
        List.of(new ListingMatch("swagkey:official_web:680", "cherry-mx2a-black", "공장 윤활", true)), List.of()))
        .prepare(dir);

    assertThat(calls).singleElement().satisfies(c ->
        assertThat(c).extracting(NewListing::getListingKey).containsExactly("swagkey:official_web:680"));
    assertThat(calls.get(0).get(0).getShopLabel()).isEqualTo("스웨그키");
    assertThat(calls.get(0).get(0).getTitle()).isEqualTo("체리 MX2A 흑축 공장윤활 110개");
    assertThat(knowns.get(0)).extracting(SheetProduct::getKey).containsExactly("cherry-mx2a-black");
    assertThat(newListings()).singleElement().satisfies(row -> {
      assertThat(row.keySet()).containsExactlyElementsOf(ShoppingFiles.LISTING_HEADER);
      assertThat(row)
          .containsEntry("판매글 id", "swagkey:official_web:680")
          .containsEntry("몰", "스웨그키")
          .containsEntry("제목", "체리 MX2A 흑축 공장윤활 110개")
          .containsEntry("상품 키", "cherry-mx2a-black")
          .containsEntry("몰별 차이", "공장 윤활")
          .containsEntry("여러 스위치", "O");
    });
    assertThat(newProducts()).isEmpty();
    assertThat(report.getNewListings()).isEqualTo(1);
    assertThat(report.getMatched()).isEqualTo(1);
    assertThat(report.getUnmatched()).isZero();
    assertThat(report.getNewProducts()).isZero();
  }

  @Test
  @DisplayName("40건씩 나누고 앞 묶음의 새 상품을 다음 묶음에 알려 준다")
  void 묶음_나누기() throws IOException {
    // 시트 두 파일이 없으면 빈 시트다
    write("collection.csv", COLLECTION_HEADER + String.join("",
        IntStream.rangeClosed(1, 45).mapToObj(i -> collected(String.valueOf(i), "게이트론 오일킹 " + i)).toList()));

    PrepareReport report = preparer((known, listings) -> {
      List<ListingMatch> matches = listings.stream().map(l -> match(l.getListingKey(), "gateron-oil-king")).toList();
      return new MatchResult(matches, known.isEmpty() ? List.of(product("gateron-oil-king")) : List.of());
    }).prepare(dir);

    assertThat(calls).extracting(List::size).containsExactly(40, 5);
    assertThat(knowns.get(0)).isEmpty();
    assertThat(knowns.get(1)).extracting(SheetProduct::getKey).containsExactly("gateron-oil-king");
    assertThat(newProducts()).singleElement().satisfies(row -> {
      assertThat(row.keySet()).containsExactlyElementsOf(ShoppingFiles.PRODUCT_HEADER);
      assertThat(row)
          .containsEntry("상품 키", "gateron-oil-king")
          .containsEntry("브랜드", "게이트론")
          .containsEntry("이름", "오일킹")
          .containsEntry("영문 이름", "Gateron Oil King")
          .containsEntry("별칭", "Oil King, 오킹")
          .containsEntry("종류", "리니어")
          .containsEntry("저소음", "")
          .containsEntry("자석축", "")
          .containsEntry("합쳐진 곳", "");
    });
    assertThat(newListings()).hasSize(45).allSatisfy(row -> assertThat(row).containsEntry("상품 키", "gateron-oil-king"));
    assertThat(report.getNewListings()).isEqualTo(45);
    assertThat(report.getMatched()).isEqualTo(45);
    assertThat(report.getNewProducts()).isEqualTo(1);

    // 두 파일을 그대로 시트에 붙이면 시트로 읽힌다
    Path sheet = Files.createDirectory(dir.resolve("sheet"));
    Files.copy(dir.resolve("new-products.csv"), sheet.resolve("products.csv"));
    Files.copy(dir.resolve("new-listings.csv"), sheet.resolve("listings.csv"));
    SheetData data = ShoppingFiles.readSheet(sheet);
    assertThat(data.getProducts()).singleElement().satisfies(p -> {
      assertThat(p.getSwitchType()).isEqualTo(SwitchType.LINEAR);
      assertThat(p.getAliases()).containsExactly("Oil King", "오킹");
    });
    assertThat(data.getListings()).hasSize(45);
  }

  @Test
  @DisplayName("없는 상품 키를 답하면 빈칸으로 둔다")
  void 없는_키는_빈칸() {
    write("products.csv", PRODUCT_HEADER + MX2A);
    write("collection.csv", COLLECTION_HEADER + collected("680", "체리 MX2A 흑축"));

    PrepareReport report = preparer((known, listings) ->
        new MatchResult(List.of(new ListingMatch("swagkey:official_web:680", "ghost", "5핀", false)), List.of()))
        .prepare(dir);

    assertThat(newListings()).singleElement().satisfies(row -> assertThat(row)
        .containsEntry("판매글 id", "swagkey:official_web:680")
        .containsEntry("상품 키", "")
        .containsEntry("몰별 차이", "5핀"));
    assertThat(report.getMatched()).isZero();
    assertThat(report.getUnmatched()).isEqualTo(1);
  }

  @Test
  @DisplayName("답이 없는 판매글은 빈칸이고, 보내지 않은 판매글의 답은 버린다")
  void 답이_없는_판매글() {
    write("products.csv", PRODUCT_HEADER + MX2A);
    write("collection.csv", COLLECTION_HEADER + collected("680", "체리 MX2A 흑축") + collected("681", "알 수 없는 스위치"));

    PrepareReport report = preparer((known, listings) -> new MatchResult(List.of(
        match("swagkey:official_web:680", "cherry-mx2a-black"),
        match("swagkey:official_web:9999", "cherry-mx2a-black")), List.of()))
        .prepare(dir);

    assertThat(newListings()).extracting(row -> row.get("판매글 id"), row -> row.get("상품 키")).containsExactly(
        tuple("swagkey:official_web:680", "cherry-mx2a-black"),
        tuple("swagkey:official_web:681", ""));
    assertThat(report.getMatched()).isEqualTo(1);
    assertThat(report.getUnmatched()).isEqualTo(1);
  }

  @Test
  @DisplayName("키 모양이 틀렸거나 이미 있는 키인 새 상품은 버리고 그 키를 가리킨 답도 빈칸이다. 합쳐진 상품은 알려 주지 않는다")
  void 틀린_새_상품() {
    write("products.csv", PRODUCT_HEADER + MX2A
        + "cherry-mx2a-black-old,체리,MX2A 흑축(옛),,,리니어,,,cherry-mx2a-black\n");
    write("collection.csv", COLLECTION_HEADER + collected("680", "a") + collected("681", "b")
        + collected("682", "c") + collected("683", "d"));

    PrepareReport report = preparer((known, listings) -> new MatchResult(List.of(
        match("swagkey:official_web:680", "Bad_Key"),
        match("swagkey:official_web:681", "cherry-mx2a-black"),
        match("swagkey:official_web:682", "gateron-oil-king"),
        match("swagkey:official_web:683", "cherry-mx2a-black-old")),
        List.of(product("Bad_Key"), product("cherry-mx2a-black"), product("gateron-oil-king"))))
        .prepare(dir);

    assertThat(knowns.get(0)).extracting(SheetProduct::getKey).containsExactly("cherry-mx2a-black");
    assertThat(newProducts()).extracting(row -> row.get("상품 키")).containsExactly("gateron-oil-king");
    assertThat(newListings()).extracting(row -> row.get("상품 키")).containsExactly("", "", "gateron-oil-king", "");
    assertThat(report.getMatched()).isEqualTo(1);
    assertThat(report.getUnmatched()).isEqualTo(3);
    assertThat(report.getNewProducts()).isEqualTo(1);
  }

  @Test
  @DisplayName("새 판매글이 없으면 매처를 부르지 않는다")
  void 새_판매글_없음() throws IOException {
    write("products.csv", PRODUCT_HEADER + MX2A);
    write("listings.csv", LISTING_HEADER + "swagkey:official_web:1302,스웨그키,Cherry MX2A,cherry-mx2a-black,비윤활,\n");
    write("collection.csv", COLLECTION_HEADER + collected("1302", "Cherry MX2A"));

    PrepareReport report = preparer((known, listings) -> {
      throw new AssertionError("부르면 안 된다");
    }).prepare(dir);

    assertThat(calls).isEmpty();
    // 머리글만 있다 (공백이 든 칸은 따옴표로 감싼다)
    assertThat(Files.readAllLines(dir.resolve("new-listings.csv"))).singleElement()
        .satisfies(line -> assertThat(line.replace("\"", "")).isEqualTo(String.join(",", ShoppingFiles.LISTING_HEADER)));
    assertThat(Files.readAllLines(dir.resolve("new-products.csv"))).singleElement()
        .satisfies(line -> assertThat(line.replace("\"", "")).isEqualTo(String.join(",", ShoppingFiles.PRODUCT_HEADER)));
    assertThat(report.getNewListings()).isZero();
    assertThat(report.getMatched()).isZero();
    assertThat(report.getUnmatched()).isZero();
    assertThat(report.getNewProducts()).isZero();
  }
}
