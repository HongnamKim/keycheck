package com.keycheck.shopping.controller;

import com.keycheck.shopping.dto.ShoppingListResponse;
import com.keycheck.shopping.dto.ShoppingSitemapItemResponse;
import com.keycheck.shopping.dto.SwitchDetailResponse;
import com.keycheck.shopping.service.ShoppingEventService;
import com.keycheck.shopping.service.ShoppingQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "부품 가격", description = "국내 몰이 파는 스위치를 모아 개당 가격으로 비교하는 조회")
@RestController
@RequestMapping("/api/shopping")
@RequiredArgsConstructor
public class ShoppingController {
  private static final String PRICE_DESCRIPTION =
      " 보이는 판매 단위: 숨기지 않은 판매글의 판매 단위 중 가격 기록이 있는 것이고, 가장 늦게 확인한 가격 하나를 쓴다."
          + " 오래된 가격: 확인 날짜가 오늘(한국 날짜)에서 14일 넘게 지난 것. 날짜는 YYYY-MM-DD.";

  private final ShoppingQueryService shoppingQueryService;
  private final ShoppingEventService shoppingEventService;

  @Operation(
      summary = "부품 가격 스위치 목록",
      description =
          "보이는 판매 단위가 하나 이상인 상품(합쳐진 상품 제외)을 쪽 나눔 없이 모두 타일로 돌려준다. 서로 다른 필터는 모두 함께 걸고,"
              + " brand·shop을 여러 번 주면 그중 하나라도 맞는 상품이다."
              + " 정렬 new: 처음 들어온 시각 최근 순(같으면 id 큰 순)."
              + " price: priceKind가 UNIT인 타일을 개당 가격 낮은 순으로 놓고, 그 뒤에 NO_UNIT, STALE, SOLD_OUT 순(같은 상태 안에서는"
              + " unitPrice 낮은 순, 모르면 뒤, 같은 값끼리는 new 순)."
              + " shops: 판매 몰 수 많은 순(같으면 new 순)."
              + " priceKind: 품절 아니고 오래되지 않은 판매 단위 중 개당 가격을 아는 것이 있으면 UNIT, 개당 가격을 모르는 것뿐이면 NO_UNIT,"
              + " 품절 아닌 것이 모두 오래됐으면 STALE(lastCheckedOn은 그중 가장 늦은 확인 날짜), 모두 품절이면 SOLD_OUT."
              + " unitPrice·packQuantity·price(몰 표시 가격)는 대표 판매 단위의 값이다: UNIT은 개당 가격이 가장 싼 것,"
              + " NO_UNIT은 몰 표시 가격이 가장 싼 것, STALE·SOLD_OUT은 상세의 맨 위 카드."
              + " shopCount는 판매 몰 수(자사몰·스마트스토어를 따로 세지 않는다), shopLabel은 한 곳일 때만 몰 이름이다."
              + " brands(가나다순)·shops(몰 순서)·checkedOn(가장 늦은 확인 날짜)은 필터와 상관없이 목록에 나오는 모든 상품 기준이다."
              + PRICE_DESCRIPTION)
  @ApiResponse(responseCode = "200", description = "성공")
  @ApiResponse(responseCode = "400", description = "허용되지 않는 type·shop·sort 값")
  @GetMapping("/switches")
  public ShoppingListResponse getSwitches(
      @Parameter(description = "검색어. 브랜드, 한글·영문 이름, 별칭에서 찾는다. 앞뒤 공백을 지우고 100자에서 자른다")
          @RequestParam(required = false)
          String q,
      @Parameter(
              description = "종류",
              schema = @Schema(allowableValues = {"all", "linear", "tactile", "clicky"}))
          @RequestParam(defaultValue = "all")
          String type,
      @Parameter(description = "저소음만") @RequestParam(defaultValue = "false") boolean silent,
      @Parameter(description = "자석축만") @RequestParam(defaultValue = "false") boolean magnetic,
      @Parameter(description = "품절 아닌 판매 단위가 있는 상품만") @RequestParam(defaultValue = "false")
          boolean inStock,
      @Parameter(
              description =
                  "브랜드. 여러 번 줄 수 있다(그중 하나). 앞뒤 공백을 지우고 대소문자 없이 같은 것만. 생략하면 전체")
          @RequestParam(required = false)
          List<String> brand,
      @Parameter(
              description = "판매 몰 코드. 여러 번 줄 수 있다(그중 한 곳의 판매 단위가 있는 상품). 생략하면 전체",
              array =
                  @ArraySchema(
                      schema =
                          @Schema(
                              allowableValues = {
                                "swagkey", "geonworks", "monstargear", "funkeys", "keynetix", "spm",
                                "txkeyboard"
                              })))
          @RequestParam(required = false)
          List<String> shop,
      @Parameter(description = "정렬", schema = @Schema(allowableValues = {"brand", "price", "shops"}))
          @RequestParam(defaultValue = "brand")
          String sort) {
    return shoppingQueryService.getSwitches(
        q, type, silent, magnetic, inStock, brand == null ? List.of() : brand,
        shop == null ? List.of() : shop, sort);
  }

  @Operation(
      summary = "부품 가격 스위치 상세",
      description =
          "상품 정보와 가격 카드(offers)를 돌려준다. 카드 순서: 품절 아닌 카드 중 개당 가격을 아는 것(개당 가격, 가격, 판매글 id 순)"
              + " → 품절 아닌 카드 중 개당 가격을 모르는 것(가격, 판매글 id 순) → 품절(개당 가격 순, 모르면 뒤)."
              + " 오래된 카드는 stale이 true이고 제 자리에 남지만 최저에서 빠진다."
              + " lowestUnitPrice는 품절 아니고 오래되지 않은 카드 중 가장 싼 개당 가격이고, cheapest는 그 값과 같은 그런 카드다."
              + " lowestPackQuantity는 첫 최저 카드의 묶음 수량, lowestShops는 최저 카드의 몰 이름(스마트스토어면 \"몰 이름 스마트스토어\")을"
              + " 카드 순서로 중복 없이 준다. url은 유입 표시(자사몰 utm_source, 스마트스토어 nt_source)를 붙인 몰 주소다."
              + " 다른 상품에 합쳐진 키로 부르면 합쳐진 곳의 상품으로 답하고 key가 그 키로 바뀐다(주소를 옮길 때 쓴다)."
              + " 보이는 판매 단위가 없으면 offers와 lowestShops는 빈 배열, shopCount는 0,"
              + " lowestUnitPrice·lowestPackQuantity와 checkedOn은 null이다."
              + PRICE_DESCRIPTION)
  @ApiResponse(responseCode = "200", description = "성공")
  @ApiResponse(responseCode = "404", description = "없는 상품 키")
  @GetMapping("/switches/{key}")
  public SwitchDetailResponse getSwitch(
      @Parameter(description = "상품 키 (예: cherry-mx2a-black)") @PathVariable String key) {
    return shoppingQueryService.getSwitch(key);
  }

  @Operation(
      summary = "부품 가격 사이트맵 목록",
      description =
          "검색 엔진 사이트맵에 넣을 상품 키와 lastModified(그 상품 판매 단위의 가장 늦은 확인 날짜, YYYY-MM-DD)를"
              + " 목록에 나오는 상품만 브랜드 순으로 모두 돌려준다.")
  @ApiResponse(responseCode = "200", description = "성공")
  @GetMapping("/sitemap")
  public List<ShoppingSitemapItemResponse> getSitemap() {
    return shoppingQueryService.getSitemap();
  }

  @Operation(
      summary = "부품 가격 사러 가기 클릭 기록",
      description =
          "몰로 나가는 클릭을 남긴다. 폼 값(application/x-www-form-urlencoded)으로 받으며"
              + " 프론트는 navigator.sendBeacon으로 보낸다.")
  @ApiResponse(responseCode = "204", description = "기록함")
  @ApiResponse(responseCode = "400", description = "listingId가 없거나 숫자가 아님")
  @ApiResponse(responseCode = "404", description = "없는 판매글")
  @PostMapping("/clicks")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void recordClick(
      @Parameter(description = "판매글 id (가격 카드의 listingId)") @RequestParam long listingId) {
    shoppingEventService.recordClick(listingId);
  }

  @Operation(
      summary = "부품 가격 검색어 기록",
      description =
          "검색어와 결과 수를 남긴다. 폼 값(application/x-www-form-urlencoded)으로 받으며"
              + " 프론트는 navigator.sendBeacon으로 보낸다. 검색어는 앞뒤 공백을 지우고 100자에서 자른다.")
  @ApiResponse(responseCode = "204", description = "기록함")
  @ApiResponse(responseCode = "400", description = "검색어가 비었거나 결과 수가 없거나 0보다 작음")
  @PostMapping("/searches")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void recordSearch(
      @Parameter(description = "검색어") @RequestParam String q,
      @Parameter(description = "검색 결과 수") @RequestParam int results) {
    shoppingEventService.recordSearch(q, results);
  }
}
