package com.keycheck.shopping.service;

import com.keycheck.shopping.domain.Channel;
import com.keycheck.shopping.domain.Listing;
import com.keycheck.shopping.domain.Offer;
import com.keycheck.shopping.domain.PriceRecord;
import com.keycheck.shopping.domain.PriceSource;
import com.keycheck.shopping.domain.Product;
import com.keycheck.shopping.domain.Shop;
import com.keycheck.shopping.dto.CollectedListing;
import com.keycheck.shopping.dto.SheetListing;
import com.keycheck.shopping.dto.SheetProduct;
import com.keycheck.shopping.dto.ShoppingBundle;
import com.keycheck.shopping.repository.ListingRepository;
import com.keycheck.shopping.repository.OfferRepository;
import com.keycheck.shopping.repository.PriceRecordRepository;
import com.keycheck.shopping.repository.ProductRepository;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 시트 두 파일(products.csv, listings.csv)과 수집 두 파일(collection.csv, coverage.csv)을 DB에 맞춘다. 상품과 묶음은
 * 시트 전체로 덮어쓰고, 가격은 수집 날짜마다 기록을 쌓는다. 한 트랜잭션이며 쓰기 전에 모두 검사한다.
 */
@Service
@RequiredArgsConstructor
public class ShoppingImporter {
  private static final String NO_OPTION = "";

  private final ProductRepository productRepository;
  private final ListingRepository listingRepository;
  private final OfferRepository offerRepository;
  private final PriceRecordRepository priceRecordRepository;

  @Transactional
  public ShoppingImportReport importDir(Path dir) {
    ShoppingBundle bundle = ShoppingFiles.read(dir);
    Map<String, Listing> listings = new HashMap<>();
    listingRepository.findAll().forEach(listing -> listings.put(listing.getListingKey(), listing));
    Map<String, Product> products = new HashMap<>();
    productRepository.findAll().forEach(product -> products.put(product.getProductKey(), product));
    check(bundle, listings, products);

    // 상품: 키로 만들거나 고친다
    Set<String> sheetProductKeys = new HashSet<>();
    int productsCreated = 0;
    int productsUpdated = 0;
    for (SheetProduct row : bundle.getProducts()) {
      sheetProductKeys.add(row.getKey());
      Product product = products.get(row.getKey());
      if (product == null) {
        products.put(row.getKey(), productRepository.save(Product.create(row.getKey(),
            row.getBrand(), row.getNameKo(), row.getNameEn(), row.getAliases(),
            row.getSwitchType(), row.isSilent(), row.isMagnetic(), row.getMergedInto())));
        productsCreated++;
      } else {
        product.update(row.getBrand(), row.getNameKo(), row.getNameEn(), row.getAliases(),
            row.getSwitchType(), row.isSilent(), row.isMagnetic(), row.getMergedInto());
        productsUpdated++;
      }
    }

    // 수집: 판매글을 만들거나 다시 보인 것으로 고치고(사진 주소 포함), 판매 단위의 가격을 기록한다
    Set<String> collectedKeys = new HashSet<>();
    int listingsCreated = 0;
    int listingsUpdated = 0;
    int pricesAdded = 0;
    int pricesReplaced = 0;
    for (CollectedListing row : bundle.getCollected()) {
      collectedKeys.add(row.getListingKey());
      Listing listing = listings.get(row.getListingKey());
      if (listing == null) {
        listing = listingRepository.save(Listing.create(row.getListingKey(), row.getShop(),
            row.getChannel(), row.getSourceProductId(), row.getTitle(), row.getUrl(),
            row.getCheckedOn()));
        listings.put(row.getListingKey(), listing);
        listingsCreated++;
      } else {
        listing.seen(row.getTitle(), row.getUrl(), row.getCheckedOn());
        listingsUpdated++;
      }
      listing.updateImageUrl(row.getImageUrl());
      if (savePrice(listing, row)) {
        pricesReplaced++;
      } else {
        pricesAdded++;
      }
    }

    // 묶음: DB의 모든 판매글을 시트대로 맞춘다
    Map<String, SheetListing> sheetListings = new HashMap<>();
    bundle.getListings().forEach(row -> sheetListings.put(row.getListingKey(), row));
    for (Listing listing : listings.values()) {
      SheetListing row = sheetListings.get(listing.getListingKey());
      if (row == null) {
        listing.unmap();
      } else {
        listing.map(products.get(row.getProductKey()), row.getVariantNote(), row.isMultiSwitch());
      }
    }

    // 시트에 없는 상품을 지운다. 묶음을 먼저 맞춰 두어 지울 상품을 가리키는 판매글이 남지 않는다.
    List<Product> removed = products.values().stream()
        .filter(product -> !sheetProductKeys.contains(product.getProductKey()))
        .toList();
    productRepository.deleteAll(removed);

    // 숨기기: 다 본 몰·채널에서 이번 수집에 없는 판매글. 지우지 않는다.
    int listingsHidden = 0;
    for (Listing listing : listings.values()) {
      boolean fullyChecked = bundle.getFullyChecked()
          .getOrDefault(listing.getShop(), Set.of())
          .contains(listing.getChannel());
      if (fullyChecked && !collectedKeys.contains(listing.getListingKey()) && !listing.isHidden()) {
        listing.hide();
        listingsHidden++;
      }
    }

    int unmappedListings = (int) listings.values().stream()
        .filter(listing -> !listing.isHidden() && listing.getProduct() == null)
        .count();
    return new ShoppingImportReport(productsCreated, productsUpdated, removed.size(),
        listingsCreated, listingsUpdated, listingsHidden, pricesAdded, pricesReplaced,
        unmappedListings);
  }

  /**
   * 쓰기 전 검사. 시트 판매글은 DB나 이번 수집에 있어야 하고, 다 봤다는 몰·채널에는 수집한 스위치가 있어야 한다. DB에 이미 상품이나
   * 묶인 판매글이 있는데 시트 탭이 비었으면 내보내기 실수로 본다(첫 가져오기는 빈 시트여도 된다).
   */
  private void check(
      ShoppingBundle bundle, Map<String, Listing> listings, Map<String, Product> products) {
    List<String> errors = new ArrayList<>();
    if (bundle.getProducts().isEmpty() && !products.isEmpty()) {
      errors.add("products.csv에 상품이 하나도 없다. 시트 내보내기를 확인해야 한다");
    }
    if (bundle.getListings().isEmpty()
        && listings.values().stream().anyMatch(listing -> listing.getProduct() != null)) {
      errors.add("listings.csv에 판매글이 하나도 없다. 시트 내보내기를 확인해야 한다");
    }
    Set<String> collectedKeys = new HashSet<>();
    bundle.getCollected().forEach(row -> collectedKeys.add(row.getListingKey()));
    for (SheetListing row : bundle.getListings()) {
      if (!listings.containsKey(row.getListingKey())
          && !collectedKeys.contains(row.getListingKey())) {
        errors.add("listings.csv " + row.getRowNumber() + "행: 수집한 적 없는 판매글");
      }
    }
    // 잘리거나 빈 수집 파일로 그 몰·채널의 판매글을 모두 숨기지 않게 한다
    for (Map.Entry<Shop, Set<Channel>> entry : bundle.getFullyChecked().entrySet()) {
      for (Channel channel : entry.getValue()) {
        boolean any = bundle.getCollected().stream()
            .anyMatch(row -> row.getShop() == entry.getKey() && row.getChannel() == channel);
        if (!any) {
          errors.add("coverage.csv: " + entry.getKey().getCode() + " " + channel.getCode()
              + "을 다 봤다고 했지만 수집에 스위치가 하나도 없다");
        }
      }
    }
    if (!errors.isEmpty()) {
      throw new ShoppingFileException(errors);
    }
  }

  /** 판매 단위(옵션 없음)의 (확인 날짜, 수동) 기록을 만들거나 바꾼다. 바꿨으면 true. */
  private boolean savePrice(Listing listing, CollectedListing row) {
    Offer offer = offerRepository.findByListingAndOptionName(listing, NO_OPTION)
        .orElseGet(() -> offerRepository.save(Offer.create(listing, NO_OPTION)));
    Optional<PriceRecord> existing = priceRecordRepository.findByOfferAndCheckedOnAndSource(
        offer, row.getCheckedOn(), PriceSource.MANUAL);
    if (existing.isPresent()) {
      existing.get().replace(row.getPriceKrw(), row.getRegularPriceKrw(), row.getPackQuantity(),
          row.getUnitPriceKrw(), row.getStockStatus());
      return true;
    }
    priceRecordRepository.save(PriceRecord.create(offer, row.getCheckedOn(), PriceSource.MANUAL,
        row.getPriceKrw(), row.getRegularPriceKrw(), row.getPackQuantity(),
        row.getUnitPriceKrw(), row.getStockStatus()));
    return false;
  }
}
