import type { Offer, SwitchTile, SwitchType } from "./api";

const TYPE_LABELS: Record<SwitchType, string> = {
  LINEAR: "리니어",
  TACTILE: "택타일",
  CLICKY: "클릭",
};

export function formatWon(n: number): string {
  return `${n.toLocaleString("en-US")}원`;
}

/** "2026-12-12" → "12/12" */
export function formatCheckedDay(date: string): string {
  const [, month, day] = date.split("-");
  return `${Number(month)}/${Number(day)}`;
}

export function switchTags(type: SwitchType | null, silent: boolean, magnetic: boolean): string[] {
  const tags: string[] = [];
  if (type) tags.push(TYPE_LABELS[type]);
  if (silent) tags.push("저소음");
  if (magnetic) tags.push("자석축");
  return tags;
}

/** 타일의 가격 칸. 가격 줄(label·amount·suffix), 덧붙임 줄(note), 가격 줄을 흐리게 할지(muted) */
export function tilePrice(tile: SwitchTile): {
  label: string | null;
  amount: string | null;
  suffix: string | null;
  note: string | null;
  muted: boolean;
} {
  const line =
    tile.unitPrice !== null
      ? { label: "개당", amount: formatWon(tile.unitPrice) }
      : tile.price != null
        ? { label: "몰 표시 가격", amount: formatWon(tile.price) }
        : { label: null, amount: null };
  const suffix = tile.priceKind === "UNIT" && line.amount !== null ? "부터" : null;
  switch (tile.priceKind) {
    case "UNIT":
      return { ...line, suffix, note: null, muted: false };
    case "NO_UNIT":
      return { ...line, suffix, note: line.amount === null ? "가격은 몰에서 확인" : null, muted: false };
    case "STALE":
      return {
        ...line,
        suffix,
        note: tile.lastCheckedOn ? `가격 확인 필요 · 마지막 확인 ${formatCheckedDay(tile.lastCheckedOn)}` : "가격 확인 필요",
        muted: true,
      };
    case "SOLD_OUT":
      return { ...line, suffix, note: "품절", muted: true };
  }
}

export function tileSubLine(tile: SwitchTile): string {
  const parts: string[] = [];
  if (tile.packQuantity !== null) parts.push(`${tile.packQuantity}개 묶음`);
  parts.push(tile.shopLabel ?? `판매 ${tile.shopCount}곳`);
  return parts.join(" · ");
}

export function offerSubPrice(offer: Offer): string {
  if (offer.packQuantity !== null) return `${offer.packQuantity}개 ${formatWon(offer.priceKrw)}`;
  if (offer.unitPriceKrw !== null) return `몰 표시 가격 ${formatWon(offer.priceKrw)}`;
  return "수량은 몰에서 확인";
}
