package com.keycheck.shopping.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 시트에 아직 없는 판매글. 준비 명령이 매처에 보낸다. */
@Getter
@RequiredArgsConstructor
public class NewListing {
  private final String listingKey;
  /** 몰 이름 (예: 스웨그키) */
  private final String shopLabel;
  private final String title;
}
