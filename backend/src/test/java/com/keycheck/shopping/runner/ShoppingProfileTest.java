package com.keycheck.shopping.runner;

import static org.assertj.core.api.Assertions.assertThat;

import com.keycheck.TestcontainersConfiguration;
import com.keycheck.crawl.scheduler.CrawlScheduler;
import com.keycheck.notice.scheduler.NoticeCollectScheduler;
import com.keycheck.notice.scheduler.NoticeSummaryScheduler;
import com.keycheck.summary.scheduler.SummaryScheduler;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * shopping 프로필은 서버 env_file처럼 작업을 켜는 값(CRAWL_ENABLED=true 등)이 있어도 모든 작업을 끈다. 실행기가 끝까지 돌도록
 * 머리글만 있는 네 파일을 준다.
 */
@SpringBootTest(
    properties = {
      "spring.profiles.active=shopping",
      "CRAWL_ENABLED=true",
      "PREFETCH_ENABLED=true",
      "THUMBNAIL_ENABLED=true",
      "NOTICE_ENABLED=true",
      "NOTICE_SUMMARY_ENABLED=true",
      "SHOPPING_COMMAND=import"
    })
@Import(TestcontainersConfiguration.class)
class ShoppingProfileTest {
  private static final Path DIR = emptyFiles();

  @Autowired private ApplicationContext context;

  private static Path emptyFiles() {
    try {
      Path dir = Files.createTempDirectory("shopping-test");
      Files.writeString(
          dir.resolve("products.csv"), "상품 키,브랜드,이름,영문 이름,별칭,종류,저소음,자석축,합쳐진 곳\n");
      Files.writeString(dir.resolve("listings.csv"), "판매글 id,몰,제목,상품 키,몰별 차이,여러 스위치\n");
      Files.writeString(
          dir.resolve("collection.csv"),
          "product_id,seller_slug,channel,source_product_id,product_type,product_title,"
              + "sale_price_krw,regular_price_krw,pack_quantity,unit_price_krw,stock_status,"
              + "product_url,observed_at_kst\n");
      Files.writeString(dir.resolve("coverage.csv"), "seller_slug,channel,coverage_status\n");
      return dir;
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  @DynamicPropertySource
  static void shoppingDir(DynamicPropertyRegistry registry) {
    registry.add("SHOPPING_DIR", () -> DIR.toString());
  }

  @Test
  @DisplayName("shopping 프로필에서는 작업 켜는 값이 있어도 스케줄러가 없다")
  void 프로필에서는_스케줄러가_없다() {
    assertThat(context.getBeansOfType(CrawlScheduler.class)).isEmpty();
    assertThat(context.getBeansOfType(SummaryScheduler.class)).isEmpty();
    assertThat(context.getBeansOfType(NoticeCollectScheduler.class)).isEmpty();
    assertThat(context.getBeansOfType(NoticeSummaryScheduler.class)).isEmpty();
    assertThat(context.getBeansOfType(ShoppingRunner.class)).hasSize(1);
  }
}
