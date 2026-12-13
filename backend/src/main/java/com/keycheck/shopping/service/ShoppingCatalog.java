package com.keycheck.shopping.service;

import com.keycheck.image.service.ThumbUrls;
import com.keycheck.shopping.domain.Listing;
import com.keycheck.shopping.domain.Offer;
import com.keycheck.shopping.domain.PriceRecord;
import com.keycheck.shopping.domain.Product;
import com.keycheck.shopping.dto.OfferView;
import com.keycheck.shopping.dto.ProductPhoto;
import com.keycheck.shopping.repository.ListingRepository;
import com.keycheck.shopping.repository.OfferRepository;
import com.keycheck.shopping.repository.PriceRecordRepository;
import com.keycheck.shopping.repository.ProductRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 상품별 보이는 판매 단위와 최신 가격을 한 번에 읽는다. 캐시하지 않고 부를 때마다 새로 읽는다. */
@Service
@RequiredArgsConstructor
public class ShoppingCatalog {
  private final ProductRepository productRepository;
  private final ListingRepository listingRepository;
  private final OfferRepository offerRepository;
  private final PriceRecordRepository priceRecordRepository;
  private final ThumbUrls thumbUrls;

  /**
   * 네 테이블을 한 번씩 읽어(쿼리 네 번) 자바에서 잇는다. 판매 단위와 가격 기록에서는 연결된 판매글·판매 단위의 id만 보므로 지연 로딩
   * 쿼리가 더 나가지 않는다.
   */
  @Transactional(readOnly = true)
  public CatalogSnapshot load() {
    Map<String, Product> products = new HashMap<>();
    Map<String, String> mergedInto = new HashMap<>();
    for (Product product : productRepository.findAll()) {
      if (product.getMergedInto() == null) {
        products.put(product.getProductKey(), product);
      } else {
        mergedInto.put(product.getProductKey(), product.getMergedInto());
      }
    }

    Map<Long, Listing> visibleListings = new HashMap<>();
    for (Listing listing : listingRepository.findAll()) {
      if (!listing.isHidden() && listing.getProduct() != null) {
        visibleListings.put(listing.getId(), listing);
      }
    }
    Map<Long, Listing> listingByOfferId = new HashMap<>();
    for (Offer offer : offerRepository.findAll()) {
      Listing listing = visibleListings.get(offer.getListing().getId());
      if (listing != null) {
        listingByOfferId.put(offer.getId(), listing);
      }
    }

    Map<Long, List<OfferView>> offersByProductId = new HashMap<>();
    for (PriceRecord record : priceRecordRepository.findLatestPerOffer()) {
      Listing listing = listingByOfferId.get(record.getOffer().getId());
      if (listing != null) {
        offersByProductId
            .computeIfAbsent(listing.getProduct().getId(), id -> new ArrayList<>())
            .add(view(listing, record));
      }
    }
    return new CatalogSnapshot(products, offersByProductId, mergedInto, photos(visibleListings));
  }

  /**
   * 상품마다 축소본이 있는 보이는 판매글 중 id가 가장 작은(가장 먼저 들어온) 판매글의 사진. 가격 순서를 쓰지 않아 가격이 바뀌어도 사진이
   * 그대로다. 공개 주소 설정이 비면 사진이 없다.
   */
  private Map<Long, ProductPhoto> photos(Map<Long, Listing> visibleListings) {
    Map<Long, Listing> firstByProductId = new HashMap<>();
    for (Listing listing : visibleListings.values()) {
      if (listing.getImageKey() != null) {
        firstByProductId.merge(
            listing.getProduct().getId(),
            listing,
            (a, b) -> a.getId() < b.getId() ? a : b);
      }
    }
    Map<Long, ProductPhoto> photos = new HashMap<>();
    firstByProductId.forEach(
        (productId, listing) -> {
          String url = thumbUrls.url(listing.getImageKey());
          if (url != null) {
            photos.put(productId, new ProductPhoto(url, listing.getShop()));
          }
        });
    return photos;
  }

  private static OfferView view(Listing listing, PriceRecord record) {
    return new OfferView(
        listing.getId(),
        listing.getShop(),
        listing.getChannel(),
        OutboundUrls.withSource(listing.getUrl(), listing.getChannel()),
        listing.getVariantNote(),
        listing.isMultiSwitch(),
        record.getPriceKrw(),
        record.getPackQuantity(),
        record.getUnitPriceKrw(),
        record.getStockStatus(),
        record.getCheckedOn());
  }
}
