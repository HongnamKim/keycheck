package com.keycheck.shopping.runner;

import com.keycheck.shopping.config.ShoppingProperties;
import com.keycheck.shopping.service.ListingMatcher;
import com.keycheck.shopping.service.ShoppingFileException;
import com.keycheck.shopping.service.ShoppingImporter;
import com.keycheck.shopping.service.ShoppingPreparer;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 부품 가격 명령을 한 번 실행하고 끝낸다. 로컬은 {@code SHOPPING_COMMAND=import SHOPPING_DIR=... ./gradlew bootRun
 * --args='--spring.profiles.active=shopping'}, 서버 컨테이너는 인자를 버리므로 환경변수(SPRING_PROFILES_ACTIVE 포함)로
 * 준다. 파일 검사에서 오류가 나면 한 줄씩 남기고 아무것도 쓰지 않은 채 실패로 끝난다.
 */
@Slf4j
@Component
@Profile("shopping")
@RequiredArgsConstructor
public class ShoppingRunner implements ApplicationRunner {
  private static final String USAGE = "SHOPPING_COMMAND(import|prepare)와 SHOPPING_DIR을 설정해야 한다";

  private final ShoppingProperties properties;
  private final ShoppingImporter importer;
  /** SUMMARIZER=claude일 때만 있다. 가져오기는 매처 없이 돈다. */
  private final ObjectProvider<ListingMatcher> matchers;

  @Override
  public void run(ApplicationArguments args) {
    if (!StringUtils.hasText(properties.getCommand()) || !StringUtils.hasText(properties.getDir())) {
      throw new IllegalStateException(USAGE);
    }
    Path dir = Path.of(properties.getDir().trim());
    try {
      switch (properties.getCommand().trim()) {
        case "import" -> log.info("부품 가격 가져오기 결과: {}", importer.importDir(dir));
        case "prepare" -> log.info("부품 가격 준비 결과: {}", preparer().prepare(dir));
        default -> throw new IllegalStateException(USAGE);
      }
    } catch (ShoppingFileException e) {
      e.getErrors().forEach(log::error);
      throw new IllegalStateException("부품 가격 파일에 오류가 있어 아무것도 쓰지 않았다", e);
    }
  }

  private ShoppingPreparer preparer() {
    ListingMatcher matcher = matchers.getIfAvailable();
    if (matcher == null) {
      throw new IllegalStateException("준비 명령은 SUMMARIZER=claude로 실행해야 한다");
    }
    return new ShoppingPreparer(matcher);
  }
}
