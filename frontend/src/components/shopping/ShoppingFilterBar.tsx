import Link from "next/link";
import type { ShopFacet } from "@/lib/api";
import { shoppingListHref, type ShoppingListQuery, type SwitchSortParam, type SwitchTypeFilter } from "@/lib/shoppingQuery";
import FilterMenu from "./FilterMenu";
import styles from "./ShoppingFilterBar.module.css";

const TYPES: [SwitchTypeFilter, string][] = [
  ["all", "전체"],
  ["linear", "리니어"],
  ["tactile", "택타일"],
  ["clicky", "클릭"],
];

const SORTS: [SwitchSortParam, string][] = [
  ["brand", "브랜드 순"],
  ["price", "개당 가격 낮은 순"],
  ["shops", "판매 몰 많은 순"],
];

/** 상자 요약: 0개 "브랜드", 1개 "브랜드 · 체리", 2개 이상 "브랜드 · 체리 외 1". 값은 상자에 보이는 순서 */
function summaryText(name: string, selected: string[]): string {
  if (selected.length === 0) return name;
  return selected.length === 1 ? `${name} · ${selected[0]}` : `${name} · ${selected[0]} 외 ${selected.length - 1}`;
}

/** 상자 안 선택지. checked가 null이면 첫 줄 "전체"(고른 게 있으면 "선택 해제", 체크 칸 없음) */
function Option({ href, label, checked, current }: { href: string; label: string; checked: boolean | null; current?: boolean }) {
  const on = checked ?? current ?? false;
  return (
    <li>
      <Link href={href} scroll={false} className={styles.option} aria-current={on ? "true" : undefined}>
        {checked !== null && <span className={`${styles.check} ${checked ? styles.checked : ""}`} aria-hidden="true" />}
        {label}
      </Link>
    </li>
  );
}

/** 목록의 종류·켜고 끄는 필터·브랜드·판매 몰·정렬 링크. 무엇을 바꾸든 목록은 처음부터 다시 그린다 */
export default function ShoppingFilterBar({
  query,
  brands,
  shops,
}: {
  query: ShoppingListQuery;
  brands: string[];
  shops: ShopFacet[];
}) {
  const href = (change: Partial<ShoppingListQuery>) => shoppingListHref({ ...query, ...change });
  const toggles: [string, boolean, Partial<ShoppingListQuery>][] = [
    ["저소음", query.silent, { silent: !query.silent }],
    ["자석축", query.magnetic, { magnetic: !query.magnetic }],
    ["판매 중만", query.stock, { stock: !query.stock }],
  ];
  const toggle = (selected: string[], value: string, order: string[]) =>
    order.filter((item) => (item === value ? !selected.includes(value) : selected.includes(item)));
  const shopLabels = shops.filter((shop) => query.shops.includes(shop.code)).map((shop) => shop.label);
  const shopCodes = shops.map((shop) => shop.code);
  return (
    <div className={styles.bar}>
      <div className={styles.filters}>
        {TYPES.map(([type, label]) => (
          <Link
            key={type}
            href={href({ type })}
            className={styles.chip}
            aria-current={query.type === type ? "page" : undefined}
          >
            {label}
          </Link>
        ))}
        <span className={styles.divider} aria-hidden="true" />
        {toggles.map(([label, on, change]) => (
          <Link key={label} href={href(change)} className={styles.chip} aria-current={on ? "true" : undefined}>
            {label}
          </Link>
        ))}
        <FilterMenu summary={summaryText("브랜드", query.brands)} on={query.brands.length > 0}>
          <ul className={styles.panel}>
            <Option
              href={href({ brands: [] })}
              label={query.brands.length > 0 ? "선택 해제" : "전체"}
              checked={null}
              current={query.brands.length === 0}
            />
            {brands.map((brand) => (
              <Option
                key={brand}
                href={href({ brands: toggle(query.brands, brand, brands) })}
                label={brand}
                checked={query.brands.includes(brand)}
              />
            ))}
          </ul>
        </FilterMenu>
        <FilterMenu summary={summaryText("판매 몰", shopLabels)} on={query.shops.length > 0}>
          <ul className={styles.panel}>
            <Option
              href={href({ shops: [] })}
              label={query.shops.length > 0 ? "선택 해제" : "전체"}
              checked={null}
              current={query.shops.length === 0}
            />
            {shops.map((shop) => (
              <Option
                key={shop.code}
                href={href({ shops: toggle(query.shops, shop.code, shopCodes) })}
                label={shop.label}
                checked={query.shops.includes(shop.code)}
              />
            ))}
          </ul>
        </FilterMenu>
      </div>
      <nav className={styles.sorts} aria-label="정렬">
        {SORTS.map(([sort, label]) => (
          <Link key={sort} href={href({ sort })} className={styles.sort} aria-current={query.sort === sort ? "true" : undefined}>
            {label}
          </Link>
        ))}
      </nav>
    </div>
  );
}
