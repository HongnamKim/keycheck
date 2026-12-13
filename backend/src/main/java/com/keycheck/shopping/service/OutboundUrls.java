package com.keycheck.shopping.service;

import com.keycheck.shopping.domain.Channel;
import org.springframework.web.util.UriComponentsBuilder;

/** 몰로 보내는 주소에 키소식 유입 표시를 붙인다 */
public final class OutboundUrls {

  private static final String SOURCE = "keysosik";

  private OutboundUrls() {}

  public static String withSource(String url, Channel channel) {
    String name = channel == Channel.SMARTSTORE ? "nt_source" : "utm_source";
    return UriComponentsBuilder.fromUriString(url).queryParam(name, SOURCE).build(true).toUriString();
  }
}
