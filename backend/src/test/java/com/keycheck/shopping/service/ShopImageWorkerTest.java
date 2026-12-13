package com.keycheck.shopping.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.keycheck.MutableClock;
import com.keycheck.TestcontainersConfiguration;
import com.keycheck.image.client.ImageDownloader;
import com.keycheck.image.client.ImageFetchException;
import com.keycheck.image.service.ThumbnailMaker;
import com.keycheck.image.storage.FakeThumbStorage;
import com.keycheck.shopping.domain.Channel;
import com.keycheck.shopping.domain.Listing;
import com.keycheck.shopping.domain.Product;
import com.keycheck.shopping.domain.Shop;
import com.keycheck.shopping.domain.SwitchType;
import com.keycheck.shopping.repository.ListingRepository;
import com.keycheck.shopping.repository.ProductRepository;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 부품 가격 사진 작업. 원본 받기는 가짜(테스트가 만든 PNG를 주소별로 돌려줌), 저장소는 메모리 가짜다. 실제 몰 이미지 호스트·R2를 부르지
 * 않는다.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ShopImageWorkerTest {
  private static final LocalDate DEC12 = LocalDate.of(2026, 12, 12);
  private static final String A = "https://shop-phinf.pstatic.test/a.jpg?type=f500_500";
  private static final String B = "https://cdn-optimized.imweb.test/upload/b.png?w=800";

  @Autowired private ProductRepository productRepository;
  @Autowired private ListingRepository listingRepository;
  @Autowired private JdbcTemplate jdbc;

  private final ImageDownloader downloader = mock(ImageDownloader.class);
  private final FakeThumbStorage storage = new FakeThumbStorage();
  private final MutableClock clock = new MutableClock();

  /** 주소 → 가짜 원본. 없는 주소는 받지 못한다(ImageFetchException). */
  private final Map<String, byte[]> originals = new HashMap<>();

  private ShopImageWorker worker;
  private Product product;
  private int nextListing = 1;

  @BeforeEach
  void setUp() {
    jdbc.execute(
        "TRUNCATE shop_price, shop_offer, shop_click, shop_search, shop_listing, shop_product"
            + " RESTART IDENTITY CASCADE");
    when(downloader.download(anyString()))
        .thenAnswer(
            invocation -> {
              String url = invocation.getArgument(0);
              byte[] original = originals.get(url);
              if (original == null) {
                throw new ImageFetchException("없는 주소: " + url);
              }
              return original;
            });
    worker = new ShopImageWorker(listingRepository, downloader, new ThumbnailMaker(), storage, clock);
    product =
        productRepository.save(
            Product.create(
                "cherry-mx2a-black", "체리", "MX2A 흑축", null, List.of(), SwitchType.LINEAR, false,
                false, null));
  }

  private static byte[] png(int width, int height) {
    BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    Graphics2D graphics = image.createGraphics();
    graphics.setColor(Color.ORANGE);
    graphics.fillRect(0, 0, width, height);
    graphics.dispose();
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try {
      ImageIO.write(image, "png", out);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return out.toByteArray();
  }

  private static int width(byte[] webp) throws IOException {
    return ImageIO.read(new ByteArrayInputStream(webp)).getWidth();
  }

  /** 상품에 묶인 판매글. imageUrl이 null이면 사진 주소가 없다 */
  private Listing listing(String imageUrl) {
    String key = "swagkey:official_web:" + nextListing++;
    Listing listing =
        Listing.create(key, Shop.SWAGKEY, Channel.WEB, key, "제목", "https://swagkey.test/" + key, DEC12);
    listing.map(product, null, false);
    listing.updateImageUrl(imageUrl);
    return listingRepository.save(listing);
  }

  private Listing reload(Listing listing) {
    return listingRepository.findById(listing.getId()).orElseThrow();
  }

  @Test
  @DisplayName("사진을 가로 640px WebP로 올리고, 같은 주소를 쓰는 판매글에도 객체 이름을 넣는다")
  void 사진을_올린다() throws IOException {
    originals.put(A, png(1000, 1000));
    Listing first = listing(A);
    Listing second = listing(A);

    assertThat(worker.makeNext()).isTrue();

    String key = ShopImageWorker.keyOf(A);
    assertThat(key).matches("shop/[0-9a-f]{32}\\.webp");
    assertThat(storage.objects).containsOnlyKeys(key);
    assertThat(width(storage.objects.get(key))).isEqualTo(640);
    assertThat(reload(first).getImageKey()).isEqualTo(key);
    assertThat(reload(first).getImageFailures()).isZero();
    assertThat(reload(second).getImageKey()).isEqualTo(key);
    assertThat(worker.makeNext()).isFalse();
    verify(downloader, times(1)).download(A);
  }

  @Test
  @DisplayName("주소가 다르면 객체 이름도 다르고, 640px보다 작은 사진은 키우지 않는다")
  void 주소마다_다른_객체() throws IOException {
    originals.put(A, png(1000, 1000));
    originals.put(B, png(500, 500));
    listing(A);
    listing(B);

    assertThat(worker.makeNext()).isTrue();
    assertThat(worker.makeNext()).isTrue();

    assertThat(ShopImageWorker.keyOf(A)).isNotEqualTo(ShopImageWorker.keyOf(B));
    assertThat(storage.objects).containsOnlyKeys(ShopImageWorker.keyOf(A), ShopImageWorker.keyOf(B));
    assertThat(width(storage.objects.get(ShopImageWorker.keyOf(B)))).isEqualTo(500);
  }

  @Test
  @DisplayName("숨긴 판매글, 묶이지 않은 판매글, 사진 주소가 없는 판매글은 사진을 만들지 않는다")
  void 대상이_아닌_판매글() {
    originals.put(A, png(800, 800));
    Listing hidden = listing(A);
    hidden.hide();
    listingRepository.save(hidden);
    Listing unmapped = listing(A);
    unmapped.unmap();
    listingRepository.save(unmapped);
    listing(null);

    assertThat(worker.makeNext()).isFalse();
    assertThat(storage.objects).isEmpty();
  }

  @Test
  @DisplayName("받지 못하면 실패를 세고, 세 번 실패한 판매글은 다시 고르지 않는다")
  void 받지_못하면_실패를_센다() {
    Listing missing = listing(B);

    for (int i = 0; i < ShopImageWorker.MAX_FAILURES; i++) {
      assertThat(worker.makeNext()).isTrue();
    }

    assertThat(reload(missing).getImageFailures()).isEqualTo(ShopImageWorker.MAX_FAILURES);
    assertThat(reload(missing).getImageKey()).isNull();
    assertThat(worker.makeNext()).isFalse();
  }

  @Test
  @DisplayName("읽을 수 없는 파일도 실패로 센다")
  void 읽을_수_없는_파일() {
    originals.put(A, "<html>not an image</html>".getBytes(StandardCharsets.UTF_8));
    Listing listing = listing(A);

    assertThat(worker.makeNext()).isTrue();

    assertThat(reload(listing).getImageFailures()).isEqualTo(1);
    assertThat(reload(listing).getImageKey()).isNull();
    assertThat(storage.objects).isEmpty();
  }

  @Test
  @DisplayName("저장소에 올릴 수 없으면 실패로 세지 않고 1분 쉰다")
  void 저장소_장애() {
    originals.put(A, png(800, 800));
    Listing listing = listing(A);
    storage.unavailable = true;

    assertThat(worker.makeNext()).isTrue();
    assertThat(reload(listing).getImageFailures()).isZero();
    assertThat(worker.makeNext()).isFalse();

    storage.unavailable = false;
    clock.advance(ShopImageWorker.ERROR_PAUSE);
    assertThat(worker.makeNext()).isTrue();
    assertThat(reload(listing).getImageKey()).isEqualTo(ShopImageWorker.keyOf(A));
  }
}
