package com.keycheck.shopping.service;

import com.keycheck.shopping.dto.CollectedListing;
import com.keycheck.shopping.dto.ListingMatch;
import com.keycheck.shopping.dto.MatchResult;
import com.keycheck.shopping.dto.NewListing;
import com.keycheck.shopping.dto.PrepareReport;
import com.keycheck.shopping.dto.SheetData;
import com.keycheck.shopping.dto.SheetListing;
import com.keycheck.shopping.dto.SheetProduct;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 부품 가격 준비 명령. 지금 시트(products.csv, listings.csv, 없으면 빈 시트)와 수집(collection.csv)을 읽어 시트에 없는 스위치
 * 판매글을 매처에 묶게 하고, 사용자가 시트에 붙여 넣을 new-listings.csv와 new-products.csv를 쓴다. 이미 있는 시트 줄은 건드리지 않는다.
 *
 * <p>빈이 아니다. 매처(Claude)는 SUMMARIZER=claude일 때만 있으므로 실행기가 매처를 찾아 만든다.
 */
@Slf4j
@RequiredArgsConstructor
public class ShoppingPreparer {
  /** 매처에 한 번에 보내는 판매글 수 */
  static final int BATCH_SIZE = 40;

  private static final String NEW_LISTINGS = "new-listings.csv";
  private static final String NEW_PRODUCTS = "new-products.csv";

  private final ListingMatcher matcher;

  /**
   * 새 판매글을 BATCH_SIZE건씩 차례로 매처에 보낸다. 앞 묶음에서 받은 새 상품은 다음 묶음의 known에 넣는다. 답의 상품 키가 known이나 받은 새
   * 상품에 없으면 빈칸이다. 키 모양이 틀렸거나 이미 있는 키인 새 상품은 버리고, 그 묶음에서 그 키를 가리킨 답도 빈칸이다.
   */
  public PrepareReport prepare(Path dir) {
    SheetData sheet = ShoppingFiles.readSheet(dir);
    List<CollectedListing> collected = ShoppingFiles.readCollection(dir.resolve("collection.csv"));
    Set<String> sheetListings =
        sheet.getListings().stream().map(SheetListing::getListingKey).collect(Collectors.toSet());
    List<NewListing> newListings = collected.stream()
        .filter(listing -> !sheetListings.contains(listing.getListingKey()))
        .map(listing -> new NewListing(listing.getListingKey(), listing.getShop().getLabel(), listing.getTitle()))
        .toList();

    // 합쳐진 상품은 판매글이 가리킬 수 없으므로 알려 주지 않는다. 새 상품 키는 합쳐진 상품 키와도 겹치면 안 된다.
    List<SheetProduct> known =
        new ArrayList<>(sheet.getProducts().stream().filter(product -> product.getMergedInto() == null).toList());
    Set<String> usedKeys =
        sheet.getProducts().stream().map(SheetProduct::getKey).collect(Collectors.toCollection(HashSet::new));
    List<SheetProduct> newProducts = new ArrayList<>();
    List<List<String>> listingRows = new ArrayList<>();
    int matched = 0;
    for (int from = 0; from < newListings.size(); from += BATCH_SIZE) {
      List<NewListing> batch = newListings.subList(from, Math.min(from + BATCH_SIZE, newListings.size()));
      MatchResult result = matcher.match(List.copyOf(known), batch);

      Set<String> rejected = new HashSet<>();
      for (SheetProduct product : result.getNewProducts()) {
        if (!ShoppingFiles.KEY_PATTERN.matcher(product.getKey()).matches() || !usedKeys.add(product.getKey())) {
          log.warn("키 모양이 틀렸거나 이미 있는 키라 새 상품을 버린다: {}", product.getKey());
          rejected.add(product.getKey());
        } else {
          known.add(product);
          newProducts.add(product);
        }
      }
      Set<String> knownKeys = known.stream().map(SheetProduct::getKey).collect(Collectors.toSet());

      Map<String, ListingMatch> answers = new HashMap<>();
      result.getMatches().forEach(match -> answers.putIfAbsent(match.getListingKey(), match));
      for (NewListing listing : batch) {
        ListingMatch answer = answers.get(listing.getListingKey());
        String productKey = answer == null ? null : answer.getProductKey();
        if (productKey != null && (rejected.contains(productKey) || !knownKeys.contains(productKey))) {
          log.warn("없는 상품 키라 빈칸으로 둔다: {} → {}", listing.getListingKey(), productKey);
          productKey = null;
        }
        if (productKey != null) {
          matched++;
        }
        listingRows.add(List.of(listing.getListingKey(), listing.getShopLabel(), listing.getTitle(),
            orEmpty(productKey), answer == null ? "" : orEmpty(answer.getVariantNote()),
            answer != null && answer.isMultiSwitch() ? "O" : ""));
      }
    }

    CsvTable.write(dir.resolve(NEW_LISTINGS), ShoppingFiles.LISTING_HEADER, listingRows);
    CsvTable.write(dir.resolve(NEW_PRODUCTS), ShoppingFiles.PRODUCT_HEADER,
        newProducts.stream().map(ShoppingPreparer::productRow).toList());
    return new PrepareReport(newListings.size(), matched, newListings.size() - matched, newProducts.size());
  }

  /** 시트 상품 탭 한 줄. 종류는 시트처럼 한국어 이름으로 쓴다. */
  private static List<String> productRow(SheetProduct product) {
    return List.of(product.getKey(), product.getBrand(), product.getNameKo(), orEmpty(product.getNameEn()),
        String.join(", ", product.getAliases()),
        product.getSwitchType() == null ? "" : product.getSwitchType().getLabel(),
        product.isSilent() ? "O" : "", product.isMagnetic() ? "O" : "", "");
  }

  private static String orEmpty(String value) {
    return value == null ? "" : value;
  }
}
