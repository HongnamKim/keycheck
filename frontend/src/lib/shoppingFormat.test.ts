import { describe, expect, it } from "vitest";
import type { Offer, SwitchTile } from "./api";
import { offerSubPrice, switchTags, tilePrice, tileSubLine } from "./shoppingFormat";

const tile: SwitchTile = {
  key: "oil-king",
  brand: "Gateron",
  nameKo: "오일킹",
  switchType: "LINEAR",
  silent: false,
  magnetic: false,
  priceKind: "UNIT",
  price: 110000,
  unitPrice: 244,
  packQuantity: 450,
  lastCheckedOn: "2026-12-12",
  shopCount: 2,
  shopLabel: null,
  imageUrl: null,
};

const offer: Offer = {
  listingId: 1,
  shopLabel: "SPM",
  channelLabel: null,
  variantNote: "",
  multiSwitch: false,
  priceKrw: 110000,
  packQuantity: 450,
  unitPriceKrw: 244,
  stockStatus: "ON_SALE",
  checkedOn: "2026-12-12",
  stale: false,
  cheapest: true,
  url: "https://example.com",
};

describe("shoppingFormat", () => {
  it("타일 가격 문구", () => {
    expect(tilePrice({ ...tile, priceKind: "UNIT" })).toEqual({
      label: "개당",
      amount: "244원",
      suffix: "부터",
      note: null,
      muted: false,
    });
    expect(tilePrice({ ...tile, priceKind: "NO_UNIT", unitPrice: null, price: 2000 })).toEqual({
      label: "몰 표시 가격",
      amount: "2,000원",
      suffix: null,
      note: null,
      muted: false,
    });
    expect(tilePrice({ ...tile, priceKind: "NO_UNIT", unitPrice: 270 })).toMatchObject({ label: "개당", suffix: null });
    expect(tilePrice({ ...tile, priceKind: "STALE", lastCheckedOn: "2026-12-12" })).toEqual({
      label: "개당",
      amount: "244원",
      suffix: null,
      note: "가격 확인 필요 · 마지막 확인 12/12",
      muted: true,
    });
    expect(tilePrice({ ...tile, priceKind: "STALE", lastCheckedOn: null })).toMatchObject({ note: "가격 확인 필요" });
    expect(tilePrice({ ...tile, priceKind: "SOLD_OUT", unitPrice: null })).toEqual({
      label: "몰 표시 가격",
      amount: "110,000원",
      suffix: null,
      note: "품절",
      muted: true,
    });
    expect(tilePrice({ ...tile, priceKind: "NO_UNIT", unitPrice: null, price: null })).toEqual({
      label: null,
      amount: null,
      suffix: null,
      note: "가격은 몰에서 확인",
      muted: false,
    });
    expect(tilePrice({ ...tile, priceKind: "SOLD_OUT", unitPrice: null, price: null })).toMatchObject({
      amount: null,
      note: "품절",
    });
  });

  it("타일 아랫줄은 묶음과 판매 몰", () => {
    expect(tileSubLine({ ...tile, packQuantity: 450, shopCount: 2, shopLabel: null })).toBe("450개 묶음 · 판매 2곳");
    expect(tileSubLine({ ...tile, packQuantity: null, shopCount: 1, shopLabel: "SPM" })).toBe("SPM");
  });

  it("카드의 가격 아랫줄", () => {
    expect(offerSubPrice({ ...offer, packQuantity: 450, priceKrw: 110000, unitPriceKrw: 244 })).toBe("450개 110,000원");
    expect(offerSubPrice({ ...offer, packQuantity: null, priceKrw: 2700, unitPriceKrw: 270 })).toBe("몰 표시 가격 2,700원");
    expect(offerSubPrice({ ...offer, packQuantity: null, priceKrw: 270, unitPriceKrw: null })).toBe("수량은 몰에서 확인");
  });

  it("태그", () => {
    expect(switchTags("LINEAR", true, false)).toEqual(["리니어", "저소음"]);
    expect(switchTags(null, false, true)).toEqual(["자석축"]);
    expect(switchTags("CLICKY", false, false)).toEqual(["클릭"]);
  });
});
