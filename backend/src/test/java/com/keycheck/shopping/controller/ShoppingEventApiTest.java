package com.keycheck.shopping.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.keycheck.MutableClock;
import com.keycheck.TestcontainersConfiguration;
import com.keycheck.shopping.domain.Channel;
import com.keycheck.shopping.domain.Listing;
import com.keycheck.shopping.domain.Shop;
import com.keycheck.shopping.domain.ShopSearch;
import com.keycheck.shopping.repository.ListingRepository;
import com.keycheck.shopping.repository.ShopClickRepository;
import com.keycheck.shopping.repository.ShopSearchRepository;
import java.time.Instant;
import java.time.LocalDate;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** 사러 가기 클릭·검색어 기록 API */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ShoppingEventApiTest.ClockConfig.class})
class ShoppingEventApiTest {
  private static final String ORIGIN = "http://localhost:3000";

  @Autowired private MockMvc mockMvc;
  @Autowired private ListingRepository listingRepository;
  @Autowired private ShopClickRepository shopClickRepository;
  @Autowired private ShopSearchRepository shopSearchRepository;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private MutableClock clock;

  @BeforeEach
  void 비운다() {
    jdbc.execute(
        "TRUNCATE shop_price, shop_offer, shop_click, shop_search, shop_listing, shop_product"
            + " RESTART IDENTITY CASCADE");
    clock.set(Instant.parse("2026-12-20T03:00:00Z"));
  }

  private Listing listing() {
    return listingRepository.save(
        Listing.create(
            "swagkey:web:1", Shop.SWAGKEY, Channel.WEB, "1", "제목", "https://swagkey.test/1",
            LocalDate.of(2026, 12, 12)));
  }

  private org.springframework.test.web.servlet.ResultActions form(String path, String body)
      throws Exception {
    return mockMvc.perform(
        post(path)
            .header("Origin", ORIGIN)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .content(body));
  }

  @Test
  @DisplayName("사러 가기 클릭을 남긴다")
  void 클릭() throws Exception {
    Listing listing = listing();

    form("/api/shopping/clicks", "listingId=" + listing.getId()).andExpect(status().isNoContent());

    assertThat(shopClickRepository.count()).isEqualTo(1);
    assertThat(shopClickRepository.findAll().get(0).getClickedAt())
        .isEqualTo(Instant.parse("2026-12-20T03:00:00Z"));
  }

  @Test
  @DisplayName("없는 판매글 클릭은 404다")
  void 없는_판매글_클릭() throws Exception {
    form("/api/shopping/clicks", "listingId=999999").andExpect(status().isNotFound());

    assertThat(shopClickRepository.count()).isZero();
  }

  @Test
  @DisplayName("판매글 값이 없거나 숫자가 아니면 400이다")
  void 판매글_값_오류() throws Exception {
    form("/api/shopping/clicks", "").andExpect(status().isBadRequest());
    form("/api/shopping/clicks", "listingId=abc").andExpect(status().isBadRequest());

    assertThat(shopClickRepository.count()).isZero();
  }

  @Test
  @DisplayName("검색어와 결과 수를 남긴다")
  void 검색어() throws Exception {
    form("/api/shopping/searches", "q=오일킹&results=0").andExpect(status().isNoContent());

    ShopSearch saved = shopSearchRepository.findAll().get(0);
    assertThat(shopSearchRepository.count()).isEqualTo(1);
    assertThat(saved.getQuery()).isEqualTo("오일킹");
    assertThat(saved.getResultCount()).isZero();
    assertThat(saved.getSearchedAt()).isEqualTo(Instant.parse("2026-12-20T03:00:00Z"));
  }

  @Test
  @DisplayName("긴 검색어는 100자로 잘라 남긴다")
  void 긴_검색어는_100자로_잘라_남긴다() throws Exception {
    form("/api/shopping/searches", "q=" + "가".repeat(300) + "&results=3")
        .andExpect(status().isNoContent());

    assertThat(shopSearchRepository.findAll().get(0).getQuery()).hasSize(100);
  }

  @Test
  @DisplayName("빈 검색어는 400이다")
  void 빈_검색어() throws Exception {
    form("/api/shopping/searches", "q=  &results=0").andExpect(status().isBadRequest());

    assertThat(shopSearchRepository.count()).isZero();
  }

  @Test
  @DisplayName("검색어의 NUL 문자는 지우고 남기며, 지워서 비면 400이다")
  void 검색어의_NUL_문자() throws Exception {
    form("/api/shopping/searches", "q=오일%00킹&results=1").andExpect(status().isNoContent());
    form("/api/shopping/searches", "q=%00&results=0").andExpect(status().isBadRequest());

    assertThat(shopSearchRepository.findAll())
        .singleElement()
        .extracting(ShopSearch::getQuery)
        .isEqualTo("오일킹");
  }

  @Test
  @DisplayName("결과 수가 음수이거나 없으면 400이다")
  void 결과_수_오류() throws Exception {
    form("/api/shopping/searches", "q=오일킹&results=-1").andExpect(status().isBadRequest());
    form("/api/shopping/searches", "q=오일킹").andExpect(status().isBadRequest());

    assertThat(shopSearchRepository.count()).isZero();
  }

  @TestConfiguration
  static class ClockConfig {
    @Bean
    @Primary
    MutableClock mutableClock() {
      return new MutableClock();
    }
  }
}
