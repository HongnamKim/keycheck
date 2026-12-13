package com.keycheck.shopping.service;

import com.keycheck.image.client.ImageDownloader;
import com.keycheck.image.client.ImageFetchException;
import com.keycheck.image.config.StorageConfig;
import com.keycheck.image.service.ThumbnailMaker;
import com.keycheck.image.service.UnreadableImageException;
import com.keycheck.image.storage.StorageUnavailableException;
import com.keycheck.image.storage.ThumbStorage;
import com.keycheck.shopping.domain.Listing;
import com.keycheck.shopping.repository.ListingRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Conditional;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

/**
 * 부품 가격 판매글의 몰 사진을 하나씩 가로 640px 이하 WebP로 줄여 저장소에 올린다 (설계 6.1). DB에는 객체 이름만 둔다. 저장소 설정이
 * 있을 때만 만든다. 실패 세기와 쉬기는 geekhack 축소본 작업(ThumbnailWorker)과 같다.
 */
@Slf4j
@Service
@Conditional(StorageConfig.Configured.class)
@RequiredArgsConstructor
public class ShopImageWorker {
  /** 이만큼 만들지 못한 판매글은 더 시도하지 않는다. 화면은 사진 자리 틀을 쓴다. */
  static final int MAX_FAILURES = 3;

  /** 저장소에 올릴 수 없을 때(접속·인증·서버 오류) 다음 시도까지 쉬는 시간 */
  static final Duration ERROR_PAUSE = Duration.ofMinutes(1);

  private final ListingRepository listingRepository;
  private final ImageDownloader downloader;
  private final ThumbnailMaker maker;
  private final ThumbStorage storage;
  private final Clock clock;

  private Instant pausedUntil = Instant.MIN;

  /**
   * 대상 중 맨 앞 판매글 하나의 사진을 올린다. 원본을 받지 못하거나 읽을 수 없으면 실패 횟수를 늘리고, 저장소에 올릴 수 없거나 예상하지
   * 못한 오류(설정 문제 등)면 상태를 그대로 두고 ERROR_PAUSE 동안 쉰다. 실패는 시도 전에 먼저 세고 사진 탓이 아니면 되돌린다(원본을
   * 펼치다 프로세스가 죽어도 같은 사진을 끝없이 고르지 않게).
   *
   * @return 대상이 있었으면 true (쉬는 중이면 false)
   */
  public boolean makeNext() {
    if (clock.instant().isBefore(pausedUntil)) {
      return false;
    }
    List<Listing> targets = listingRepository.findImageTargets(MAX_FAILURES, Limit.of(1));
    if (targets.isEmpty()) {
      return false;
    }
    Listing listing = targets.getFirst();
    listingRepository.incrementImageFailures(listing.getId());
    boolean imageFault = false;
    try {
      byte[] small = maker.make(downloader.download(listing.getImageUrl()), ThumbnailMaker.SMALL_WIDTH);
      String key = keyOf(listing.getImageUrl());
      storage.put(key, small);
      listingRepository.markImage(listing.getImageUrl(), key);
    } catch (ImageFetchException | UnreadableImageException e) {
      imageFault = true;
      log.warn(
          "부품 가격 사진을 만들지 못했다({}/{}): listing={}, url={}",
          listing.getImageFailures() + 1,
          MAX_FAILURES,
          listing.getListingKey(),
          listing.getImageUrl(),
          e);
    } catch (StorageUnavailableException e) {
      log.error("축소본 저장소를 쓸 수 없어 {} 쉰다: listing={}", ERROR_PAUSE, listing.getListingKey(), e);
      pausedUntil = clock.instant().plus(ERROR_PAUSE);
    } catch (RuntimeException | Error e) {
      log.error(
          "부품 가격 사진 작업 중 예상하지 못한 오류로 {} 쉰다: listing={}",
          ERROR_PAUSE,
          listing.getListingKey(),
          e);
      pausedUntil = clock.instant().plus(ERROR_PAUSE);
    } finally {
      if (!imageFault) {
        listingRepository.decrementImageFailures(listing.getId());
      }
    }
    return true;
  }

  /**
   * 사진 주소로 정하는 객체 이름. 같은 주소는 같은 객체라 한 번만 올리고, 주소가 바뀌면 새 객체가 되어 오래 캐시한 옛 사진을 보이지 않는다.
   */
  static String keyOf(String imageUrl) {
    try {
      byte[] hash =
          MessageDigest.getInstance("SHA-256").digest(imageUrl.getBytes(StandardCharsets.UTF_8));
      return "shop/" + HexFormat.of().formatHex(hash).substring(0, 32) + ".webp";
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
