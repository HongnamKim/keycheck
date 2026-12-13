package com.keycheck.shopping.service;

import java.util.List;
import lombok.Getter;

/** CSV 검사에서 나온 오류를 모아 알린다. 각 오류는 "파일 이름 N행: 내용" 형식이다. */
@Getter
public class ShoppingFileException extends RuntimeException {

  private final List<String> errors;

  public ShoppingFileException(List<String> errors) {
    super(String.join("\n", errors));
    this.errors = List.copyOf(errors);
  }
}
