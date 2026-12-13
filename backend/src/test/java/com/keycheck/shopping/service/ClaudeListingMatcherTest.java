package com.keycheck.shopping.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.keycheck.shopping.domain.SwitchType;
import com.keycheck.shopping.dto.MatchResult;
import com.keycheck.shopping.dto.NewListing;
import com.keycheck.shopping.dto.SheetProduct;
import com.keycheck.summary.FakeAnthropicServer;
import com.keycheck.summary.config.ClaudeProperties;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** 실제 Anthropic API 대신 FakeAnthropicServer(127.0.0.1)에 요청한다 */
class ClaudeListingMatcherTest {
  private static final SheetProduct 흑축 = new SheetProduct("cherry-mx2a-black", "체리", "MX2A 흑축",
      "Cherry MX2A Black", List.of("사신흑"), SwitchType.LINEAR, false, false, null);
  private static final NewListing 스웨그키_1302 = new NewListing("swagkey:official_web:1302", "스웨그키",
      "Cherry MX2A 비윤활 흑축 키보드 스위치 - 450개 벌크");

  private FakeAnthropicServer server;
  private AnthropicClient client;
  private ClaudeListingMatcher matcher;

  @BeforeEach
  void setUp() throws Exception {
    server = new FakeAnthropicServer();
    client = server.client(AnthropicOkHttpClient.builder().apiKey("sk-ant-test"));
    matcher = new ClaudeListingMatcher(client,
        new ClaudeProperties("claude-opus-5-5", "low", 8192, Duration.ofMinutes(2), true));
  }

  @AfterEach
  void tearDown() {
    client.close();
    server.close();
  }

  /** text 블록 하나(앞에 생각 블록)를 담은 응답 */
  private static String response(String stopReason, String text) {
    return """
        {"id": "msg_1", "type": "message", "role": "assistant", "model": "claude-opus-5-5",
         "content": [{"type": "thinking", "thinking": "", "signature": "sig"},
                     {"type": "text", "text": %s}],
         "stop_reason": "%s", "stop_sequence": null,
         "usage": {"input_tokens": 1200, "output_tokens": 300}}
        """.formatted(JsonMapper.shared().writeValueAsString(text), stopReason);
  }

  @Test
  @DisplayName("알려진 상품과 새 판매글을 보내고 묶음 답을 읽는다")
  void 묶음_답을_읽는다() {
    server.responseBody = response("end_turn", """
        {"matches":[{"listingKey":"swagkey:official_web:1302","productKey":"cherry-mx2a-black",
        "variantNote":"비윤활","multiSwitch":false}],"newProducts":[]}""");

    MatchResult result = matcher.match(List.of(흑축), List.of(스웨그키_1302));

    assertThat(result.getMatches()).singleElement().satisfies(match -> {
      assertThat(match.getListingKey()).isEqualTo("swagkey:official_web:1302");
      assertThat(match.getProductKey()).isEqualTo("cherry-mx2a-black");
      assertThat(match.getVariantNote()).isEqualTo("비윤활");
      assertThat(match.isMultiSwitch()).isFalse();
    });
    assertThat(result.getNewProducts()).isEmpty();
    assertThat(server.requestBody).contains("cherry-mx2a-black").contains("450개 벌크").contains("\"output_config\"");
  }

  @Test
  @DisplayName("지시문은 이름을 읽을 수 있는 처음 보는 스위치도 새 상품으로 만들게 하고, 빈칸은 이름을 못 읽거나 이미 있는 상품과 같은지 애매할 때만 쓰게 한다")
  void 처음_보는_스위치도_새_상품으로_만들게_한다() {
    assertThat(ClaudeListingMatcher.SYSTEM_PROMPT)
        .contains("처음 보는 제조사나 모델이어도 제목에 이름이 있으면 만든다")
        .contains("모르는 스위치라는 이유로 비우지 않는다")
        .contains("null은 아래 두 경우에만 쓴다")
        .doesNotContain("어떤 스위치인지 알 수 없으면 만들지 않는다");
  }

  @Test
  @DisplayName("제안한 새 상품을 시트 상품으로 읽는다")
  void 새_상품을_읽는다() {
    server.responseBody = response("end_turn", """
        {"matches":[{"listingKey":"swagkey:official_web:1302","productKey":"gateron-oil-king",
        "variantNote":null,"multiSwitch":true}],
        "newProducts":[{"key":"gateron-oil-king","brand":"게이트론","nameKo":"오일킹","nameEn":null,
        "aliases":["Oil King"],"switchType":"LINEAR","silent":false,"magnetic":true}]}""");

    MatchResult result = matcher.match(List.of(), List.of(스웨그키_1302));

    assertThat(result.getMatches()).singleElement().satisfies(match -> {
      assertThat(match.getVariantNote()).isNull();
      assertThat(match.isMultiSwitch()).isTrue();
    });
    assertThat(result.getNewProducts()).singleElement().satisfies(product -> {
      assertThat(product.getKey()).isEqualTo("gateron-oil-king");
      assertThat(product.getBrand()).isEqualTo("게이트론");
      assertThat(product.getNameKo()).isEqualTo("오일킹");
      assertThat(product.getNameEn()).isNull();
      assertThat(product.getAliases()).containsExactly("Oil King");
      assertThat(product.getSwitchType()).isEqualTo(SwitchType.LINEAR);
      assertThat(product.isSilent()).isFalse();
      assertThat(product.isMagnetic()).isTrue();
      assertThat(product.getMergedInto()).isNull();
    });
  }

  @Test
  @DisplayName("거절하거나 끝까지 답하지 않으면 예외다")
  void 거절() {
    server.responseBody = response("refusal", "");

    assertThatThrownBy(() -> matcher.match(List.of(흑축), List.of(스웨그키_1302)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("거절");

    server.responseBody = response("max_tokens", "{\"matches\": [");

    assertThatThrownBy(() -> matcher.match(List.of(흑축), List.of(스웨그키_1302)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("max_tokens");
  }
}
