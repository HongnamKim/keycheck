package com.keycheck.shopping.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import java.util.List;

@Getter
@RequiredArgsConstructor
public class SheetData {
  private final List<SheetProduct> products;
  private final List<SheetListing> listings;
}
