import { describe, expect, it } from "vitest";
import { isProductKey, parseShoppingListQuery, shoppingApiSearch, shoppingListHref } from "./shoppingQuery";

describe("shoppingQuery", () => {
  it("잘못된 값은 기본값으로 읽는다", () => {
    expect(parseShoppingListQuery({ type: "foo", sort: "views", shop: "SPM!", silent: "yes" })).toEqual({
      q: "",
      type: "all",
      silent: false,
      magnetic: false,
      stock: false,
      brands: [],
      shops: [],
      sort: "brand",
    });
  });

  it("몰은 아는 몰 코드만 받는다", () => {
    expect(parseShoppingListQuery({ shop: "foo" }).shops).toEqual([]);
    expect(parseShoppingListQuery({ shop: "txkeyboard" }).shops).toEqual(["txkeyboard"]);
    expect(parseShoppingListQuery({ shop: ["spm", "foo", "swagkey", "spm"] }).shops).toEqual(["spm", "swagkey"]);
  });

  it("브랜드는 문자열이든 배열이든 받고 공백·빈 값·중복을 걸러낸다", () => {
    expect(parseShoppingListQuery({ brand: " 체리 " }).brands).toEqual(["체리"]);
    expect(parseShoppingListQuery({ brand: ["체리", " ", "게이트론", "체리"] }).brands).toEqual(["체리", "게이트론"]);
    expect(parseShoppingListQuery({ brand: "" }).brands).toEqual([]);
  });

  it("브랜드·몰은 같은 이름을 되풀이한 주소로 만든다", () => {
    const q = parseShoppingListQuery({ stock: "1", brand: ["체리", "게이트론"], shop: ["spm", "swagkey"], sort: "price" });
    expect(shoppingListHref(q)).toBe(
      "/shopping?stock=1&brand=%EC%B2%B4%EB%A6%AC&brand=%EA%B2%8C%EC%9D%B4%ED%8A%B8%EB%A1%A0&shop=spm&shop=swagkey&sort=price",
    );
  });

  it("기본값을 뺀 목록 주소를 만든다", () => {
    const q = parseShoppingListQuery({ type: "linear", silent: "1", sort: "price", q: " 오일킹 " });
    expect(shoppingListHref(q)).toBe("/shopping?q=%EC%98%A4%EC%9D%BC%ED%82%B9&type=linear&silent=1&sort=price");
    expect(shoppingListHref(parseShoppingListQuery({}))).toBe("/shopping");
    expect(parseShoppingListQuery({ sort: "new" }).sort).toBe("brand");
  });

  it("API 쿼리는 stock을 inStock으로 바꾼다", () => {
    const q = parseShoppingListQuery({ stock: "1", shop: ["spm", "swagkey"], brand: ["체리", "게이트론"] });
    expect(shoppingApiSearch(q).toString()).toBe(
      "type=all&inStock=true&brand=%EC%B2%B4%EB%A6%AC&brand=%EA%B2%8C%EC%9D%B4%ED%8A%B8%EB%A1%A0&shop=spm&shop=swagkey&sort=brand",
    );
  });

  it("상품 키 모양을 검사한다", () => {
    expect(isProductKey("cherry-mx2a-black")).toBe(true);
    expect(isProductKey("Cherry")).toBe(false);
    expect(isProductKey("a--b")).toBe(false);
  });
});
