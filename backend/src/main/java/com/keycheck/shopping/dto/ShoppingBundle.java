package com.keycheck.shopping.dto;

import com.keycheck.shopping.domain.Channel;
import com.keycheck.shopping.domain.Shop;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Getter
@RequiredArgsConstructor
public class ShoppingBundle {
  private final List<SheetProduct> products;
  private final List<SheetListing> listings;
  private final List<CollectedListing> collected;
  private final Map<Shop, Set<Channel>> fullyChecked;
}
