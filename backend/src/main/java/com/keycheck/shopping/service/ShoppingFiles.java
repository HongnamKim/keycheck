package com.keycheck.shopping.service;

import com.keycheck.shopping.domain.Channel;
import com.keycheck.shopping.domain.Shop;
import com.keycheck.shopping.domain.StockStatus;
import com.keycheck.shopping.domain.SwitchType;
import com.keycheck.shopping.dto.CollectedListing;
import com.keycheck.shopping.dto.SheetData;
import com.keycheck.shopping.dto.SheetListing;
import com.keycheck.shopping.dto.SheetProduct;
import com.keycheck.shopping.dto.ShoppingBundle;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** 시트 두 파일과 수집 두 파일을 읽고 검사한다. 오류는 모아서 한 번에 알린다. */
public final class ShoppingFiles {

  public static final List<String> PRODUCT_HEADER =
      List.of("상품 키", "브랜드", "이름", "영문 이름", "별칭", "종류", "저소음", "자석축", "합쳐진 곳");
  public static final List<String> LISTING_HEADER =
      List.of("판매글 id", "몰", "제목", "상품 키", "몰별 차이", "여러 스위치");

  private static final String PRODUCTS = "products.csv";
  private static final String LISTINGS = "listings.csv";
  private static final String COLLECTION = "collection.csv";
  private static final String COVERAGE = "coverage.csv";

  static final Pattern KEY_PATTERN = Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");

  private static final List<String> COLLECTION_HEADER = List.of("product_id", "seller_slug", "channel",
      "source_product_id", "product_type", "product_title", "sale_price_krw", "regular_price_krw",
      "pack_quantity", "unit_price_krw", "stock_status", "product_url", "observed_at_kst");
  private static final List<String> COVERAGE_HEADER = List.of("seller_slug", "channel", "coverage_status");

  private ShoppingFiles() {
  }

  /** 가져오기용. readSheet와 달리 시트 두 파일이 꼭 있어야 한다(빠진 파일로 상품이 모두 지워지지 않게). */
  public static ShoppingBundle read(Path dir) {
    List<String> errors = new ArrayList<>();
    for (String name : List.of(PRODUCTS, LISTINGS)) {
      if (!Files.exists(dir.resolve(name))) {
        errors.add(name + "가 없다");
      }
    }
    SheetData sheet = readSheet(dir, errors);
    List<CollectedListing> collected = readCollection(dir.resolve(COLLECTION), errors);
    Map<Shop, Set<Channel>> fullyChecked = readCoverage(dir.resolve(COVERAGE), errors);
    if (!errors.isEmpty()) {
      throw new ShoppingFileException(errors);
    }
    return new ShoppingBundle(sheet.getProducts(), sheet.getListings(), collected, fullyChecked);
  }

  public static SheetData readSheet(Path dir) {
    List<String> errors = new ArrayList<>();
    SheetData sheet = readSheet(dir, errors);
    if (!errors.isEmpty()) {
      throw new ShoppingFileException(errors);
    }
    return sheet;
  }

  public static List<CollectedListing> readCollection(Path file) {
    List<String> errors = new ArrayList<>();
    List<CollectedListing> collected = readCollection(file, errors);
    if (!errors.isEmpty()) {
      throw new ShoppingFileException(errors);
    }
    return collected;
  }

  // 시트 ------------------------------------------------------------------

  private static SheetData readSheet(Path dir, List<String> errors) {
    List<CsvTable.CsvRow> productRows = readSheetFile(dir.resolve(PRODUCTS), PRODUCT_HEADER, errors);
    List<CsvTable.CsvRow> listingRows = readSheetFile(dir.resolve(LISTINGS), LISTING_HEADER, errors);

    Map<String, Integer> keyRows = new HashMap<>();
    Map<String, String> mergedOf = new HashMap<>();
    for (int i = 0; i < productRows.size(); i++) {
      CsvTable.CsvRow csvRow = productRows.get(i);
      Map<String, String> row = csvRow.getValues();
      String key = cell(row, "상품 키");
      if (KEY_PATTERN.matcher(key).matches() && !keyRows.containsKey(key)) {
        keyRows.put(key, csvRow.getNumber());
        mergedOf.put(key, cell(row, "합쳐진 곳"));
      }
    }

    List<SheetProduct> products = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    for (int i = 0; i < productRows.size(); i++) {
      CsvTable.CsvRow csvRow = productRows.get(i);
      Map<String, String> row = csvRow.getValues();
      Errors rowErrors = new Errors(errors, PRODUCTS, csvRow.getNumber());
      String key = cell(row, "상품 키");
      if (!KEY_PATTERN.matcher(key).matches()) {
        rowErrors.add("상품 키는 영문 소문자·숫자·하이픈이어야 한다: " + key);
      } else if (!seen.add(key)) {
        rowErrors.add("상품 키가 겹친다: " + key);
      }
      String brand = cell(row, "브랜드");
      if (brand.isEmpty()) {
        rowErrors.add("브랜드가 비었다");
      }
      String nameKo = cell(row, "이름");
      if (nameKo.isEmpty()) {
        rowErrors.add("이름이 비었다");
      }
      SwitchType switchType = null;
      String typeLabel = cell(row, "종류");
      if (!typeLabel.isEmpty()) {
        switchType = SwitchType.byLabel(typeLabel).orElse(null);
        if (switchType == null) {
          rowErrors.add("종류는 리니어·택타일·클릭 중 하나여야 한다: " + typeLabel);
        }
      }
      boolean silent = flag(row, "저소음", rowErrors);
      boolean magnetic = flag(row, "자석축", rowErrors);
      String mergedInto = cell(row, "합쳐진 곳");
      if (!mergedInto.isEmpty()) {
        if (!keyRows.containsKey(mergedInto)) {
          rowErrors.add("합쳐진 곳이 시트에 없는 상품 키다: " + mergedInto);
        } else if (!mergedOf.get(mergedInto).isEmpty()) {
          rowErrors.add("합쳐진 곳이 다시 합쳐진 상품이다: " + mergedInto);
        }
      }
      products.add(new SheetProduct(key, brand, nameKo, emptyToNull(cell(row, "영문 이름")),
          aliases(cell(row, "별칭")), switchType, silent, magnetic, emptyToNull(mergedInto)));
    }

    List<SheetListing> listings = new ArrayList<>();
    Set<String> seenListings = new HashSet<>();
    for (int i = 0; i < listingRows.size(); i++) {
      CsvTable.CsvRow csvRow = listingRows.get(i);
      Map<String, String> row = csvRow.getValues();
      Errors rowErrors = new Errors(errors, LISTINGS, csvRow.getNumber());
      String listingKey = cell(row, "판매글 id");
      if (listingKey.isEmpty()) {
        rowErrors.add("판매글 id가 비었다");
      } else if (!seenListings.add(listingKey)) {
        rowErrors.add("판매글 id가 겹친다: " + listingKey);
      }
      String productKey = cell(row, "상품 키");
      if (!productKey.isEmpty()) {
        if (!keyRows.containsKey(productKey)) {
          rowErrors.add("상품 탭에 없는 상품 키다: " + productKey);
        } else if (!mergedOf.get(productKey).isEmpty()) {
          rowErrors.add("합쳐진 상품은 가리킬 수 없다: " + productKey);
        }
      }
      boolean multiSwitch = flag(row, "여러 스위치", rowErrors);
      listings.add(new SheetListing(listingKey, emptyToNull(productKey), emptyToNull(cell(row, "몰별 차이")),
          multiSwitch, csvRow.getNumber()));
    }
    return new SheetData(products, listings);
  }

  /** 파일이 없거나 머리글만 있으면 빈 목록이다. */
  private static List<CsvTable.CsvRow> readSheetFile(Path file, List<String> header, List<String> errors) {
    if (!Files.exists(file)) {
      return List.of();
    }
    List<CsvTable.CsvRow> rows = CsvTable.readNumbered(file);
    return checkHeader(file, rows, header, errors) ? rows : List.of();
  }

  // 수집 ------------------------------------------------------------------

  private static List<CollectedListing> readCollection(Path file, List<String> errors) {
    String name = file.getFileName().toString();
    List<CsvTable.CsvRow> rows = readRequired(file, COLLECTION_HEADER, errors);
    List<CollectedListing> collected = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    for (int i = 0; i < rows.size(); i++) {
      CsvTable.CsvRow csvRow = rows.get(i);
      Map<String, String> row = csvRow.getValues();
      if (!"switch".equals(cell(row, "product_type"))) {
        continue;
      }
      Errors rowErrors = new Errors(errors, name, csvRow.getNumber());
      int before = errors.size();
      String listingKey = cell(row, "product_id");
      Shop shop = Shop.byCode(cell(row, "seller_slug")).orElse(null);
      if (shop == null) {
        rowErrors.add("알 수 없는 몰이다: " + cell(row, "seller_slug"));
      }
      Channel channel = Channel.byCode(cell(row, "channel")).orElse(null);
      if (channel == null) {
        rowErrors.add("알 수 없는 채널이다: " + cell(row, "channel"));
      }
      String sourceProductId = cell(row, "source_product_id");
      String expectedId = cell(row, "seller_slug") + ":" + cell(row, "channel") + ":" + sourceProductId;
      if (!listingKey.equals(expectedId)) {
        rowErrors.add("product_id가 seller_slug:channel:source_product_id와 다르다: " + listingKey);
      } else if (!seen.add(listingKey)) {
        rowErrors.add("product_id가 겹친다: " + listingKey);
      }
      String title = cell(row, "product_title");
      if (title.isBlank()) {
        rowErrors.add("product_title이 비었다");
      }
      String url = cell(row, "product_url");
      if (!isOutboundUrl(url, channel)) {
        rowErrors.add("product_url은 http(s) 절대 주소여야 한다: " + url);
      }
      StockStatus stockStatus = StockStatus.byCode(cell(row, "stock_status")).orElse(null);
      if (stockStatus == null) {
        rowErrors.add("알 수 없는 재고 상태다: " + cell(row, "stock_status"));
      }
      Integer price = positiveInt(row, "sale_price_krw", true, rowErrors);
      Integer regularPrice = positiveInt(row, "regular_price_krw", false, rowErrors);
      Integer packQuantity = positiveInt(row, "pack_quantity", false, rowErrors);
      Integer unitPrice = unitPrice(row, rowErrors);
      LocalDate checkedOn = null;
      try {
        checkedOn = LocalDate.parse(cell(row, "observed_at_kst"));
      } catch (DateTimeParseException e) {
        rowErrors.add("observed_at_kst는 yyyy-MM-dd여야 한다: " + cell(row, "observed_at_kst"));
      }
      // 사진 주소 열은 없어도 된다(사진 없음)
      String imageUrl = emptyToNull(cell(row, "image_url"));
      if (imageUrl != null && !isHttpUrl(imageUrl)) {
        rowErrors.add("image_url은 http(s) 절대 주소여야 한다: " + imageUrl);
      }
      if (errors.size() == before) {
        collected.add(new CollectedListing(listingKey, shop, channel, sourceProductId, title, url, price,
            regularPrice, packQuantity, unitPrice, stockStatus, checkedOn, imageUrl));
      }
    }
    return collected;
  }

  /** 서버가 받을 수 있는 http(s) 절대 주소인지 */
  private static boolean isHttpUrl(String url) {
    try {
      URI uri = new URI(url);
      return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
          && uri.getHost() != null && !uri.getHost().isBlank();
    } catch (URISyntaxException e) {
      return false;
    }
  }

  /** 화면이 몰로 내보낼 때와 같이 유입 표시를 붙일 수 있는 http(s) 절대 주소인지 */
  private static boolean isOutboundUrl(String url, Channel channel) {
    try {
      URI uri = new URI(url);
      String scheme = uri.getScheme();
      if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
        return false;
      }
      if (uri.getHost() == null || uri.getHost().isBlank()) {
        return false;
      }
      OutboundUrls.withSource(url, channel);
      return true;
    } catch (URISyntaxException | IllegalArgumentException e) {
      return false;
    }
  }

  private static Map<Shop, Set<Channel>> readCoverage(Path file, List<String> errors) {
    String name = file.getFileName().toString();
    List<CsvTable.CsvRow> rows = readRequired(file, COVERAGE_HEADER, errors);
    Map<Shop, Set<Channel>> fullyChecked = new EnumMap<>(Shop.class);
    Set<String> seen = new HashSet<>();
    for (int i = 0; i < rows.size(); i++) {
      CsvTable.CsvRow csvRow = rows.get(i);
      Map<String, String> row = csvRow.getValues();
      Errors rowErrors = new Errors(errors, name, csvRow.getNumber());
      Shop shop = Shop.byCode(cell(row, "seller_slug")).orElse(null);
      if (shop == null) {
        rowErrors.add("알 수 없는 몰이다: " + cell(row, "seller_slug"));
      }
      Channel channel = Channel.byCode(cell(row, "channel")).orElse(null);
      if (channel == null) {
        rowErrors.add("알 수 없는 채널이다: " + cell(row, "channel"));
      }
      if (shop == null || channel == null) {
        continue;
      }
      if (!seen.add(shop.getCode() + " " + channel.getCode())) {
        rowErrors.add("몰·채널이 겹친다: " + shop.getCode() + " " + channel.getCode());
      } else if ("checked_listings".equals(cell(row, "coverage_status"))) {
        fullyChecked.computeIfAbsent(shop, key -> EnumSet.noneOf(Channel.class)).add(channel);
      }
    }
    return fullyChecked;
  }

  /** 없어도 되는 시트와 달리 수집 파일은 꼭 있어야 한다. */
  private static List<CsvTable.CsvRow> readRequired(Path file, List<String> header, List<String> errors) {
    String name = file.getFileName().toString();
    if (!Files.exists(file)) {
      errors.add(name + ": 파일이 없다");
      return List.of();
    }
    List<CsvTable.CsvRow> rows = CsvTable.readNumbered(file);
    return checkHeader(file, rows, header, errors) ? rows : List.of();
  }

  // 공통 ------------------------------------------------------------------

  /** 머리글이 모자라면 오류를 더하고 false. 행이 없으면 머리글을 알 수 없어 검사하지 않는다. */
  private static boolean checkHeader(Path file, List<CsvTable.CsvRow> rows, List<String> header,
      List<String> errors) {
    if (rows.isEmpty()) {
      return true;
    }
    boolean ok = true;
    for (String column : header) {
      if (!rows.get(0).getValues().containsKey(column)) {
        errors.add(file.getFileName() + " 1행: 머리글에 '" + column + "' 칸이 없다");
        ok = false;
      }
    }
    return ok;
  }

  private static String cell(Map<String, String> row, String column) {
    String value = row.get(column);
    return value == null ? "" : value;
  }

  private static String emptyToNull(String value) {
    return value.isEmpty() ? null : value;
  }

  private static List<String> aliases(String value) {
    return Arrays.stream(value.split(",")).map(String::trim).filter(alias -> !alias.isEmpty()).toList();
  }

  private static boolean flag(Map<String, String> row, String column, Errors rowErrors) {
    String value = cell(row, column);
    if (value.isEmpty()) {
      return false;
    }
    if (!value.equals("O")) {
      rowErrors.add(column + "은 O 또는 빈칸이어야 한다: " + value);
      return false;
    }
    return true;
  }

  /** 양의 정수. 필수가 아니면 빈칸은 null이다. 오류면 null(필수는 0)을 돌려준다. */
  private static Integer positiveInt(Map<String, String> row, String column, boolean required, Errors rowErrors) {
    String value = cell(row, column);
    if (value.isEmpty() && !required) {
      return null;
    }
    try {
      int number = Integer.parseInt(value);
      if (number > 0) {
        return number;
      }
    } catch (NumberFormatException e) {
      // 아래 오류로 알린다
    }
    rowErrors.add(column + "은 양의 정수여야 한다: " + value);
    return required ? 0 : null;
  }

  private static Integer unitPrice(Map<String, String> row, Errors rowErrors) {
    String value = cell(row, "unit_price_krw");
    if (value.isEmpty()) {
      return null;
    }
    try {
      int rounded = new BigDecimal(value).setScale(0, RoundingMode.HALF_UP).intValueExact();
      if (rounded > 0) {
        return rounded;
      }
    } catch (NumberFormatException | ArithmeticException e) {
      // 아래 오류로 알린다
    }
    rowErrors.add("unit_price_krw는 반올림해 1 이상인 수여야 한다: " + value);
    return null;
  }

  /** 한 행의 오류를 "파일 이름 N행: 내용" 형식으로 모은다. */
  private static final class Errors {

    private final List<String> errors;
    private final String file;
    private final int row;

    private Errors(List<String> errors, String file, int row) {
      this.errors = errors;
      this.file = file;
      this.row = row;
    }

    private void add(String message) {
      errors.add(file + " " + row + "행: " + message);
    }
  }
}
