package com.keycheck.shopping.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ShopTest {
  @Test
  @DisplayName("CSV 몰 코드로 몰을 찾는다")
  void 몰_코드로_찾는다() {
    assertThat(Shop.byCode("swagkey")).contains(Shop.SWAGKEY);
    assertThat(Shop.byCode("txkeyboard")).map(Shop::getLabel).contains("TX키보드");
    assertThat(Shop.byCode("unknown")).isEmpty();
    assertThat(Channel.byCode("naver_smartstore")).contains(Channel.SMARTSTORE);
    assertThat(StockStatus.byCode("not_marked_sold_out")).contains(StockStatus.ON_SALE);
    assertThat(SwitchType.byLabel("택타일")).contains(SwitchType.TACTILE);
  }
}
