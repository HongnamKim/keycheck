package com.keycheck.shopping.config;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 부품 가격 명령(shopping 프로필) 설정. 서버 컨테이너는 인자를 받지 않으므로 환경변수로 준다. */
@Getter
@RequiredArgsConstructor
@ConfigurationProperties("keycheck.shopping")
public class ShoppingProperties {
  /** import(가져오기) 또는 prepare(준비) */
  private final String command;

  /** products.csv, listings.csv, collection.csv, coverage.csv가 든 폴더 */
  private final String dir;
}
