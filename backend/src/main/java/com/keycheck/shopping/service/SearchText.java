package com.keycheck.shopping.service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** 상품 검색용 글자 정리와 비교 */
public final class SearchText {

  private static final Pattern WHITESPACE = Pattern.compile("\\s+");

  private SearchText() {}

  public static String normalize(String text) {
    String nfkc = Normalizer.normalize(text, Normalizer.Form.NFKC);
    return WHITESPACE.matcher(nfkc.toLowerCase(Locale.ROOT)).replaceAll("");
  }

  public static boolean matches(String query, List<String> fields) {
    String target = normalize(String.join("", fields));
    for (String word : WHITESPACE.split(query.trim())) {
      if (!word.isEmpty() && !target.contains(normalize(word))) {
        return false;
      }
    }
    return true;
  }
}
