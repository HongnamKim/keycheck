package com.keycheck.shopping.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SearchTextTest {

  @Test
  @DisplayName("한글 이름, 영문 이름, 별칭, 브랜드로 찾는다")
  void 검색() {
    List<String> oilKing = List.of("게이트론", "오일킹", "Gateron Oil King");
    List<String> cherry = List.of("체리", "MX2A 흑축", "Cherry MX2A Black", "사신흑");

    assertThat(SearchText.matches("오일킹", oilKing)).isTrue();
    assertThat(SearchText.matches("Oil King", oilKing)).isTrue();
    assertThat(SearchText.matches("oilking", oilKing)).isTrue();
    assertThat(SearchText.matches("체리 흑축", cherry)).isTrue();
    assertThat(SearchText.matches("사신흑", cherry)).isTrue();
    assertThat(SearchText.matches("적축", oilKing)).isFalse();
    assertThat(SearchText.matches("   ", oilKing)).isTrue();
  }

  @Test
  @DisplayName("정규화는 전각을 반각으로, 대문자를 소문자로 바꾸고 공백을 없앤다")
  void 정규화() {
    assertThat(SearchText.normalize(" ＭＸ２Ａ  Black ")).isEqualTo("mx2ablack");
  }
}
