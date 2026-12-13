package com.keycheck.shopping.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.keycheck.shopping.domain.Channel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OutboundUrlsTest {

  @Test
  @DisplayName("자사몰은 utm_source, 스마트스토어는 nt_source를 붙인다")
  void 유입_표시() {
    assertThat(OutboundUrls.withSource("https://www.swagkey.kr/21/?idx=1302", Channel.WEB))
        .isEqualTo("https://www.swagkey.kr/21/?idx=1302&utm_source=keysosik");
    assertThat(
            OutboundUrls.withSource(
                "https://smartstore.naver.com/swagkey/products/9524829384", Channel.SMARTSTORE))
        .isEqualTo("https://smartstore.naver.com/swagkey/products/9524829384?nt_source=keysosik");
    assertThat(
            OutboundUrls.withSource(
                "https://geonworks.kr/product/%EC%B2%B4%EB%A6%AC/726/category/89/display/1/",
                Channel.WEB))
        .isEqualTo(
            "https://geonworks.kr/product/%EC%B2%B4%EB%A6%AC/726/category/89/display/1/?utm_source=keysosik");
  }
}
