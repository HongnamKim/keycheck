package com.keycheck.shopping.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.keycheck.MutableClock;
import com.keycheck.TestcontainersConfiguration;
import com.keycheck.shopping.domain.Channel;
import com.keycheck.shopping.domain.Listing;
import com.keycheck.shopping.domain.Offer;
import com.keycheck.shopping.domain.PriceRecord;
import com.keycheck.shopping.domain.PriceSource;
import com.keycheck.shopping.domain.Product;
import com.keycheck.shopping.domain.Shop;
import com.keycheck.shopping.domain.StockStatus;
import com.keycheck.shopping.domain.SwitchType;
import com.keycheck.shopping.repository.ListingRepository;
import com.keycheck.shopping.repository.OfferRepository;
import com.keycheck.shopping.repository.PriceRecordRepository;
import com.keycheck.shopping.repository.ProductRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

/** 부품 가격 조회 API. 데이터는 저장소로 직접 넣는다. 오늘은 한국 날짜 2026-12-20이다. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ShoppingApiTest.ClockConfig.class})
class ShoppingApiTest {
  private static final LocalDate DEC12 = LocalDate.of(2026, 12, 12);

  /** 오늘(12/20)에서 14일 넘게 지난 확인 날짜 */
  private static final LocalDate DEC1 = LocalDate.of(2026, 12, 1);

  @Autowired private MockMvc mockMvc;
  @Autowired private ProductRepository productRepository;
  @Autowired private ListingRepository listingRepository;
  @Autowired private OfferRepository offerRepository;
  @Autowired private PriceRecordRepository priceRecordRepository;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private MutableClock clock;

  private int nextListing = 1;

  @BeforeEach
  void 비운다() {
    jdbc.execute(
        "TRUNCATE shop_price, shop_offer, shop_click, shop_search, shop_listing, shop_product"
            + " RESTART IDENTITY CASCADE");
    clock.set(Instant.parse("2026-12-20T03:00:00Z"));
  }

  private Product product(String key, String brand, String nameKo) {
    return product(key, brand, nameKo, null, List.of(), SwitchType.LINEAR, false, false, null);
  }

  private Product product(
      String key,
      String brand,
      String nameKo,
      String nameEn,
      List<String> aliases,
      SwitchType type,
      boolean silent,
      boolean magnetic,
      String mergedInto) {
    return productRepository.save(
        Product.create(key, brand, nameKo, nameEn, aliases, type, silent, magnetic, mergedInto));
  }

  private Product black() {
    return product(
        "cherry-mx2a-black", "체리", "MX2A 흑축", "Cherry MX2A Black", List.of("사신흑"),
        SwitchType.LINEAR, false, false, null);
  }

  /** 판매글 하나와 그 판매 단위(옵션 없음)의 가격 기록 하나 */
  private Listing sell(
      Product product,
      Shop shop,
      Channel channel,
      String url,
      int price,
      Integer pack,
      Integer unit,
      StockStatus stock,
      LocalDate checkedOn) {
    String key = shop.getCode() + ":" + channel.getCode() + ":" + nextListing++;
    Listing listing = Listing.create(key, shop, channel, key, "제목", url, checkedOn);
    listing.map(product, null, false);
    listing = listingRepository.save(listing);
    Offer offer = offerRepository.save(Offer.create(listing, ""));
    priceRecordRepository.save(
        PriceRecord.create(
            offer, checkedOn, PriceSource.MANUAL, price, null, pack, unit, stock));
    return listing;
  }

  /** 자사몰, 판매 중, 12/12 확인 */
  private Listing sell(Product product, Shop shop, int price, Integer pack, Integer unit) {
    return sell(
        product, shop, Channel.WEB, "https://" + shop.getCode() + ".test/" + nextListing, price,
        pack, unit, StockStatus.ON_SALE, DEC12);
  }

  @Test
  @DisplayName("목록은 보이는 판매 단위가 있는 상품을 타일로 돌려준다")
  void 목록_타일() throws Exception {
    Product black = black();
    sell(
        black, Shop.GEONWORKS, Channel.SMARTSTORE, "https://smartstore.naver.com/geonworks/products/1",
        110000, 450, 244, StockStatus.ON_SALE, DEC12);
    sell(black, Shop.SWAGKEY, 110000, 450, 244);

    mockMvc
        .perform(get("/api/shopping/switches"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items", hasSize(1)))
        .andExpect(jsonPath("$.items[0].key").value("cherry-mx2a-black"))
        .andExpect(jsonPath("$.items[0].brand").value("체리"))
        .andExpect(jsonPath("$.items[0].nameKo").value("MX2A 흑축"))
        .andExpect(jsonPath("$.items[0].switchType").value("LINEAR"))
        .andExpect(jsonPath("$.items[0].silent").value(false))
        .andExpect(jsonPath("$.items[0].magnetic").value(false))
        .andExpect(jsonPath("$.items[0].priceKind").value("UNIT"))
        .andExpect(jsonPath("$.items[0].unitPrice").value(244))
        .andExpect(jsonPath("$.items[0].packQuantity").value(450))
        .andExpect(jsonPath("$.items[0].lastCheckedOn").doesNotExist())
        .andExpect(jsonPath("$.items[0].shopCount").value(2))
        .andExpect(jsonPath("$.items[0].shopLabel").doesNotExist())
        .andExpect(jsonPath("$.brands").value(contains("체리")))
        .andExpect(jsonPath("$.shops[*].code").value(contains("swagkey", "geonworks")))
        .andExpect(jsonPath("$.shops[*].label").value(contains("스웨그키", "지온웍스")))
        .andExpect(jsonPath("$.checkedOn").value("2026-12-12"));
  }

  @Test
  @DisplayName("필터와 검색은 모두 함께 건다")
  void 필터와_검색() throws Exception {
    sell(
        product(
            "outemu-peach-v3", "오테뮤", "피치 V3", "Outemu Peach V3", List.of(),
            SwitchType.LINEAR, true, false, null),
        Shop.SWAGKEY, 3000, 10, 300);
    sell(
        product(
            "outemu-peach-v2", "오테뮤", "피치 V2", null, List.of("복숭아"), SwitchType.LINEAR,
            false, false, null),
        Shop.SWAGKEY, 3000, 10, 300);
    sell(
        product(
            "outemu-peach-tactile", "오테뮤", "피치 택타일", null, List.of(), SwitchType.TACTILE,
            true, false, null),
        Shop.SWAGKEY, 3000, 10, 300);
    sell(product("spm-hmx-cloud", "SPM", "SPM x HMX 클라우드"), Shop.SPM, 3500, 10, 350);
    sell(
        product(
            "gateron-magnetic-jade", "게이트론", "자석축 제이드", null, List.of(),
            SwitchType.LINEAR, false, true, null),
        Shop.MONSTARGEAR, 5000, 10, 500);
    sell(
        product("kailh-box-white", "카일", "박스 백축", null, List.of(), SwitchType.CLICKY, false,
            false, null),
        Shop.SWAGKEY, Channel.WEB, "https://swagkey.test/white", 3000, 10, 300,
        StockStatus.SOLD_OUT, DEC12);

    mockMvc
        .perform(
            get("/api/shopping/switches")
                .param("type", "linear")
                .param("silent", "true")
                .param("q", "피치"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[*].key").value(contains("outemu-peach-v3")));
    mockMvc
        .perform(get("/api/shopping/switches").param("shop", "spm"))
        .andExpect(jsonPath("$.items[*].key").value(contains("spm-hmx-cloud")))
        // brands·shops는 필터와 상관없이 전체 기준
        .andExpect(jsonPath("$.brands").value(contains("SPM", "게이트론", "오테뮤", "카일")))
        .andExpect(
            jsonPath("$.shops[*].code").value(contains("swagkey", "monstargear", "spm")));
    mockMvc
        .perform(get("/api/shopping/switches").param("inStock", "true"))
        .andExpect(jsonPath("$.items", hasSize(5)))
        .andExpect(jsonPath("$.items[*].key").value(not(hasItem("kailh-box-white"))));
    mockMvc
        .perform(get("/api/shopping/switches").param("brand", " spm "))
        .andExpect(jsonPath("$.items[*].key").value(contains("spm-hmx-cloud")));
    // 같은 종류 안에서 여러 개를 고르면 그중 하나라도 맞는 상품
    mockMvc
        .perform(get("/api/shopping/switches").param("brand", "spm", "게이트론"))
        .andExpect(
            jsonPath("$.items[*].key")
                .value(containsInAnyOrder("spm-hmx-cloud", "gateron-magnetic-jade")));
    mockMvc
        .perform(get("/api/shopping/switches").param("shop", "spm", "monstargear"))
        .andExpect(
            jsonPath("$.items[*].key")
                .value(containsInAnyOrder("spm-hmx-cloud", "gateron-magnetic-jade")));
    mockMvc
        .perform(
            get("/api/shopping/switches")
                .param("brand", "오테뮤", "카일")
                .param("shop", "swagkey")
                .param("type", "tactile"))
        .andExpect(jsonPath("$.items[*].key").value(contains("outemu-peach-tactile")));
    mockMvc
        .perform(get("/api/shopping/switches").param("magnetic", "true"))
        .andExpect(jsonPath("$.items[*].key").value(contains("gateron-magnetic-jade")));
    mockMvc
        .perform(get("/api/shopping/switches").param("q", "복숭아"))
        .andExpect(jsonPath("$.items[*].key").value(contains("outemu-peach-v2")));
    mockMvc
        .perform(get("/api/shopping/switches").param("q", "outemu v3"))
        .andExpect(jsonPath("$.items[*].key").value(contains("outemu-peach-v3")));
  }

  @Test
  @DisplayName("개당 가격 정렬은 가격을 모르는 상품을 뒤로 보낸다")
  void 가격_정렬() throws Exception {
    // 브랜드 순과 다르게 넣는다
    sell(
        product("kailh-box-white", "카일", "박스 백축"),
        Shop.SWAGKEY, Channel.WEB, "https://swagkey.test/white", 100, 1, 100,
        StockStatus.SOLD_OUT, DEC12);
    sell(black(), Shop.SWAGKEY, 110000, 450, 244);
    sell(
        product("gateron-oil-king", "게이트론", "오일킹"),
        Shop.MONSTARGEAR, Channel.WEB, "https://monstargear.test/oil", 150, 1, 150,
        StockStatus.ON_SALE, DEC1);
    sell(product("hmx-himu", "HMX", "하이무"), Shop.SPM, 3990, 35, 114);
    sell(product("ttc-gold-pink", "TTC", "금분홍"), Shop.FUNKEYS, 270, null, null);

    mockMvc
        .perform(get("/api/shopping/switches").param("sort", "price"))
        .andExpect(status().isOk())
        .andExpect(
            jsonPath("$.items[*].key")
                .value(
                    contains(
                        "hmx-himu",
                        "cherry-mx2a-black",
                        "ttc-gold-pink",
                        "gateron-oil-king",
                        "kailh-box-white")))
        .andExpect(jsonPath("$.items[1].price").value(110000))
        .andExpect(jsonPath("$.items[2].priceKind").value("NO_UNIT"))
        .andExpect(jsonPath("$.items[2].price").value(270))
        .andExpect(jsonPath("$.items[2].unitPrice").value(nullValue()))
        .andExpect(jsonPath("$.items[3].priceKind").value("STALE"))
        .andExpect(jsonPath("$.items[3].lastCheckedOn").value("2026-12-01"))
        .andExpect(jsonPath("$.items[3].price").value(150))
        .andExpect(jsonPath("$.items[3].unitPrice").value(150))
        .andExpect(jsonPath("$.items[4].priceKind").value("SOLD_OUT"))
        .andExpect(jsonPath("$.items[4].price").value(100))
        .andExpect(jsonPath("$.items[4].packQuantity").value(1));
    // 기본 정렬은 브랜드 순
    mockMvc
        .perform(get("/api/shopping/switches"))
        .andExpect(
            jsonPath("$.items[*].key")
                .value(
                    contains(
                        "hmx-himu",
                        "ttc-gold-pink",
                        "gateron-oil-king",
                        "cherry-mx2a-black",
                        "kailh-box-white")));
  }

  @Test
  @DisplayName("기본 정렬은 브랜드(대소문자 무시) 순이고 브랜드가 같으면 이름 순이다")
  void 브랜드_순() throws Exception {
    // 브랜드 순과 다르게 넣는다
    for (Product product :
        List.of(
            product("kailh-box-white", "카일", "박스 백축"),
            product("cherry-mx2a-brown", "체리", "MX2A 갈축"),
            product("keygeek-swagkey-b1", "Keygeek x 스웨그키", "B1"),
            black(),
            product("ktt-strawberry", "KTT", "딸기"),
            product("gateron-oil-king", "게이트론", "오일킹"),
            product("keygeek-raw", "KEYGEEK", "RAW"))) {
      sell(product, Shop.SWAGKEY, 3000, 10, 300);
    }
    List<String> byBrand =
        List.of(
            "keygeek-raw", "keygeek-swagkey-b1", "ktt-strawberry", "gateron-oil-king",
            "cherry-mx2a-brown", "cherry-mx2a-black", "kailh-box-white");

    mockMvc
        .perform(get("/api/shopping/switches"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[*].key").value(contains(byBrand.toArray())));
    mockMvc
        .perform(get("/api/shopping/switches").param("sort", "brand"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[*].key").value(contains(byBrand.toArray())));
    mockMvc
        .perform(get("/api/shopping/switches").param("sort", "new"))
        .andExpect(status().isBadRequest());

    // 개당 가격·판매 몰 수가 같으면 브랜드 순이다
    Product cheap = product("ttc-gold-pink", "TTC", "금분홍");
    sell(cheap, Shop.SWAGKEY, 2000, 10, 200);
    sell(cheap, Shop.SPM, 2000, 10, 200);
    List<String> cheapFirst = new ArrayList<>(List.of("ttc-gold-pink"));
    cheapFirst.addAll(byBrand);
    mockMvc
        .perform(get("/api/shopping/switches").param("sort", "price"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[*].key").value(contains(cheapFirst.toArray())));
    mockMvc
        .perform(get("/api/shopping/switches").param("sort", "shops"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[*].key").value(contains(cheapFirst.toArray())));
  }

  @Test
  @DisplayName("판매 몰 많은 순은 판매 몰 수가 많은 상품부터다")
  void 판매_몰_정렬() throws Exception {
    Product peach = product("outemu-peach-v3", "오테뮤", "피치 V3");
    sell(peach, Shop.SWAGKEY, 3000, 10, 300);
    sell(peach, Shop.GEONWORKS, 3000, 10, 300);
    sell(peach, Shop.SPM, 3000, 10, 300);
    sell(product("tx-solo", "TX", "TX 단독"), Shop.TXKEYBOARD, 5000, 10, 500);
    Product black = black();
    sell(black, Shop.SWAGKEY, 110000, 450, 244);
    sell(black, Shop.GEONWORKS, 110000, 450, 244);

    mockMvc
        .perform(get("/api/shopping/switches").param("sort", "shops"))
        .andExpect(status().isOk())
        .andExpect(
            jsonPath("$.items[*].key")
                .value(contains("outemu-peach-v3", "cherry-mx2a-black", "tx-solo")))
        .andExpect(jsonPath("$.items[0].shopCount").value(3))
        .andExpect(jsonPath("$.items[2].shopCount").value(1))
        .andExpect(jsonPath("$.items[2].shopLabel").value("TX키보드"));
  }

  @Test
  @DisplayName("이상한 검색어도 오류가 아니다")
  void 이상한_검색어도_오류가_아니다() throws Exception {
    sell(black(), Shop.SWAGKEY, 110000, 450, 244);

    mockMvc
        .perform(get("/api/shopping/switches").param("q", "   "))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items", hasSize(1)));
    mockMvc
        .perform(get("/api/shopping/switches").param("q", "%_*?"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items").isEmpty());
    mockMvc
        .perform(get("/api/shopping/switches").param("q", "가".repeat(500)))
        .andExpect(status().isOk());
    // 100자에서 자르므로 뒤의 "없는말"은 검색어에 들지 않는다
    mockMvc
        .perform(get("/api/shopping/switches").param("q", "흑축" + " ".repeat(98) + "없는말"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items", hasSize(1)));
  }

  @Test
  @DisplayName("허용되지 않는 필터 값은 400이다")
  void 잘못된_필터() throws Exception {
    mockMvc
        .perform(get("/api/shopping/switches").param("type", "foo"))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(get("/api/shopping/switches").param("shop", "nowhere"))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(get("/api/shopping/switches").param("sort", "views"))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("상세는 카드 순서와 최저 표시를 돌려준다")
  void 상세() throws Exception {
    Product black = black();
    // 시안의 흑축 6줄. 카드 순서와 다르게 넣는다
    sell(black, Shop.SWAGKEY, 270, null, null);
    sell(black, Shop.MONSTARGEAR, 810, 3, 270);
    sell(black, Shop.MONSTARGEAR, 810, 3, 270);
    sell(
        black, Shop.GEONWORKS, Channel.SMARTSTORE,
        "https://smartstore.naver.com/geonworks/products/4", 109800, 450, 244,
        StockStatus.LOW_STOCK, DEC12);
    sell(
        black, Shop.SWAGKEY, Channel.WEB, "https://www.swagkey.kr/21/?idx=1302", 109800, 450, 244,
        StockStatus.ON_SALE, DEC12);
    sell(black, Shop.MONSTARGEAR, 810, 3, 270);

    mockMvc
        .perform(get("/api/shopping/switches/cherry-mx2a-black"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.key").value("cherry-mx2a-black"))
        .andExpect(jsonPath("$.brand").value("체리"))
        .andExpect(jsonPath("$.nameKo").value("MX2A 흑축"))
        .andExpect(jsonPath("$.nameEn").value("Cherry MX2A Black"))
        .andExpect(jsonPath("$.aliases").value(contains("사신흑")))
        .andExpect(jsonPath("$.switchType").value("LINEAR"))
        .andExpect(jsonPath("$.silent").value(false))
        .andExpect(jsonPath("$.magnetic").value(false))
        .andExpect(jsonPath("$.shopCount").value(3))
        .andExpect(jsonPath("$.lowestUnitPrice").value(244))
        .andExpect(jsonPath("$.lowestPackQuantity").value(450))
        .andExpect(jsonPath("$.lowestShops").value(contains("지온웍스 스마트스토어", "스웨그키")))
        .andExpect(jsonPath("$.checkedOn").value("2026-12-12"))
        .andExpect(jsonPath("$.offers", hasSize(6)))
        .andExpect(jsonPath("$.offers[0].listingId").value(4))
        .andExpect(jsonPath("$.offers[0].shopLabel").value("지온웍스"))
        .andExpect(jsonPath("$.offers[0].channelLabel").value("스마트스토어"))
        .andExpect(jsonPath("$.offers[0].variantNote").doesNotExist())
        .andExpect(jsonPath("$.offers[0].multiSwitch").value(false))
        .andExpect(jsonPath("$.offers[0].priceKrw").value(109800))
        .andExpect(jsonPath("$.offers[0].packQuantity").value(450))
        .andExpect(jsonPath("$.offers[0].unitPriceKrw").value(244))
        .andExpect(jsonPath("$.offers[0].stockStatus").value("LOW_STOCK"))
        .andExpect(jsonPath("$.offers[0].checkedOn").value("2026-12-12"))
        .andExpect(jsonPath("$.offers[0].stale").value(false))
        .andExpect(jsonPath("$.offers[0].cheapest").value(true))
        .andExpect(
            jsonPath("$.offers[0].url")
                .value("https://smartstore.naver.com/geonworks/products/4?nt_source=keysosik"))
        .andExpect(jsonPath("$.offers[1].channelLabel").doesNotExist())
        .andExpect(jsonPath("$.offers[1].cheapest").value(true))
        .andExpect(
            jsonPath("$.offers[1].url")
                .value("https://www.swagkey.kr/21/?idx=1302&utm_source=keysosik"))
        .andExpect(jsonPath("$.offers[2].cheapest").value(false))
        .andExpect(jsonPath("$.offers[*].listingId").value(contains(4, 5, 2, 3, 6, 1)))
        .andExpect(jsonPath("$.offers[5].unitPriceKrw").doesNotExist());
  }

  @Test
  @DisplayName("오래된 가격은 stale이고 최저에서 빠진다")
  void 오래된_가격() throws Exception {
    Product black = black();
    sell(
        black, Shop.MONSTARGEAR, Channel.WEB, "https://monstargear.test/1", 150, 1, 150,
        StockStatus.ON_SALE, DEC1);
    sell(black, Shop.SWAGKEY, 109800, 450, 244);

    mockMvc
        .perform(get("/api/shopping/switches/cherry-mx2a-black"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.offers[0].unitPriceKrw").value(150))
        .andExpect(jsonPath("$.offers[0].stale").value(true))
        .andExpect(jsonPath("$.offers[0].cheapest").value(false))
        .andExpect(jsonPath("$.offers[1].cheapest").value(true))
        .andExpect(jsonPath("$.lowestUnitPrice").value(244))
        .andExpect(jsonPath("$.lowestShops").value(contains("스웨그키")));
  }

  @Test
  @DisplayName("합쳐진 상품의 상세는 옮겨 간 상품으로 답한다")
  void 합쳐진_상품() throws Exception {
    sell(black(), Shop.SWAGKEY, 109800, 450, 244);
    product("old-key", "체리", "MX2A 흑축 옛", null, List.of(), null, false, false,
        "cherry-mx2a-black");

    mockMvc
        .perform(get("/api/shopping/switches/old-key"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.key").value("cherry-mx2a-black"))
        .andExpect(jsonPath("$.nameKo").value("MX2A 흑축"))
        .andExpect(jsonPath("$.offers", hasSize(1)));
  }

  @Test
  @DisplayName("판매글이 없는 상품은 목록에서 빠지고 상세는 빈 가격 비교다")
  void 판매글이_없는_상품은_목록에서_빠지고_상세는_빈_가격_비교다() throws Exception {
    sell(black(), Shop.SWAGKEY, 109800, 450, 244);
    Listing hidden = sell(product("hidden-switch", "체리", "숨긴 스위치"), Shop.SPM, 3000, 10, 300);
    hidden.hide();
    listingRepository.save(hidden);
    product("unmapped-switch", "체리", "판매글 없는 스위치");

    mockMvc
        .perform(get("/api/shopping/switches"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[*].key").value(contains("cherry-mx2a-black")))
        .andExpect(jsonPath("$.shops[*].code").value(contains("swagkey")));
    mockMvc
        .perform(get("/api/shopping/sitemap"))
        .andExpect(jsonPath("$[*].key").value(contains("cherry-mx2a-black")));
    mockMvc
        .perform(get("/api/shopping/switches/hidden-switch"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.key").value("hidden-switch"))
        .andExpect(jsonPath("$.offers").isEmpty())
        .andExpect(jsonPath("$.shopCount").value(0))
        .andExpect(jsonPath("$.lowestUnitPrice").doesNotExist())
        .andExpect(jsonPath("$.lowestPackQuantity").doesNotExist())
        .andExpect(jsonPath("$.lowestShops").isEmpty())
        .andExpect(jsonPath("$.checkedOn").doesNotExist());
    mockMvc
        .perform(get("/api/shopping/switches/unmapped-switch"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.offers").isEmpty());
  }

  @Test
  @DisplayName("없는 상품은 404다")
  void 없는_상품() throws Exception {
    mockMvc
        .perform(get("/api/shopping/switches/no-such-key"))
        .andExpect(status().isNotFound());
  }

  /** 판매글에 사진 주소를 넣는다. key가 있으면 사진을 만든 것이다 */
  private void photo(Listing listing, String key) {
    jdbc.update(
        "update shop_listing set image_url = ?, image_key = ? where id = ?",
        "https://img.example.com/" + listing.getId() + ".jpg", key, listing.getId());
  }

  @Test
  @DisplayName("상품 사진은 보이는 판매글 중 사진을 만든, 가장 먼저 들어온 판매글의 축소본이다")
  void 상품_사진() throws Exception {
    Product black = black();
    Listing hidden = sell(black, Shop.GEONWORKS, 100000, 450, 222);
    Listing notReady = sell(black, Shop.SWAGKEY, 109800, 450, 244);
    Listing first = sell(black, Shop.MONSTARGEAR, 110000, 450, 244);
    Listing later = sell(black, Shop.FUNKEYS, 105000, 450, 233);
    photo(hidden, "shop/hidden.webp");
    jdbc.update("update shop_listing set hidden = true where id = ?", hidden.getId());
    photo(notReady, null);
    photo(first, "shop/first.webp");
    photo(later, "shop/later.webp");

    mockMvc
        .perform(get("/api/shopping/switches"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].imageUrl").value("https://img.test/shop/first.webp"));
    mockMvc
        .perform(get("/api/shopping/switches/cherry-mx2a-black"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.imageUrl").value("https://img.test/shop/first.webp"))
        .andExpect(jsonPath("$.imageShopLabel").value("몬스타기어"));
  }

  @Test
  @DisplayName("사진을 만든 판매글이 없으면 사진이 없다")
  void 사진이_없는_상품() throws Exception {
    Product black = black();
    Listing listing = sell(black, Shop.SWAGKEY, 109800, 450, 244);
    photo(listing, null);

    mockMvc
        .perform(get("/api/shopping/switches"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].imageUrl").value(nullValue()));
    mockMvc
        .perform(get("/api/shopping/switches/cherry-mx2a-black"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.imageUrl").value(nullValue()))
        .andExpect(jsonPath("$.imageShopLabel").value(nullValue()));
  }

  @Test
  @DisplayName("사이트맵은 목록에 나오는 상품과 마지막 확인 날짜다")
  void 사이트맵() throws Exception {
    Product black = black();
    sell(
        black, Shop.MONSTARGEAR, Channel.WEB, "https://monstargear.test/1", 150, 1, 150,
        StockStatus.ON_SALE, DEC1);
    sell(black, Shop.SWAGKEY, 109800, 450, 244);
    product("unmapped-switch", "체리", "판매글 없는 스위치");

    mockMvc
        .perform(get("/api/shopping/sitemap"))
        .andExpect(status().isOk())
        .andExpect(
            content()
                .json(
                    "[{\"key\": \"cherry-mx2a-black\", \"lastModified\": \"2026-12-12\"}]",
                    JsonCompareMode.STRICT));
  }

  @TestConfiguration(proxyBeanMethods = false)
  static class ClockConfig {
    @Bean
    @Primary
    MutableClock mutableClock() {
      return new MutableClock();
    }
  }
}
