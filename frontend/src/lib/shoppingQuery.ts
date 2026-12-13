export type SwitchTypeFilter = "all" | "linear" | "tactile" | "clicky";

/** 정렬: 브랜드 순(기본), 개당 가격 낮은 순, 파는 몰 많은 순 */
export type SwitchSortParam = "brand" | "price" | "shops";

/** 부품 가격 목록(/shopping)의 상태. 쿼리에서 읽는다 */
export interface ShoppingListQuery {
  q: string;
  type: SwitchTypeFilter;
  silent: boolean;
  magnetic: boolean;
  stock: boolean;
  brands: string[];
  shops: string[];
  sort: SwitchSortParam;
}

type SearchParams = Record<string, string | string[] | undefined>;

/** 목록이 처음에 그리고, 끝에 닿을 때마다 더 그리는 타일 수 */
export const SHOPPING_PAGE_SIZE = 48;

const TYPES: readonly SwitchTypeFilter[] = ["all", "linear", "tactile", "clicky"];
const SORTS: readonly SwitchSortParam[] = ["brand", "price", "shops"];
/** 백엔드 Shop의 몰 코드. 모르는 몰은 백엔드가 400으로 답하니 미리 거른다 */
const SHOPS: readonly string[] = ["swagkey", "geonworks", "monstargear", "funkeys", "keynetix", "spm", "txkeyboard"];
const MAX_QUERY_LENGTH = 100;

function first(value: string | string[] | undefined): string {
  return (Array.isArray(value) ? value[0] : value) ?? "";
}

/** 문자열이든 배열이든 받아 앞뒤 공백·빈 값·중복을 없앤다 */
function many(value: string | string[] | undefined): string[] {
  const values = Array.isArray(value) ? value : value === undefined ? [] : [value];
  return [...new Set(values.map((item) => item.trim()).filter((item) => item !== ""))];
}

function pick<T extends string>(value: string | string[] | undefined, allowed: readonly T[]): T {
  return allowed.find((item) => item === value) ?? allowed[0];
}

/** 잘못된 값은 오류 없이 기본값으로 바꾼다 */
export function parseShoppingListQuery(params: SearchParams): ShoppingListQuery {
  return {
    q: first(params.q).trim().slice(0, MAX_QUERY_LENGTH),
    type: pick(params.type, TYPES),
    silent: params.silent === "1",
    magnetic: params.magnetic === "1",
    stock: params.stock === "1",
    brands: many(params.brand),
    shops: many(params.shop).filter((shop) => SHOPS.includes(shop)),
    sort: pick(params.sort, SORTS),
  };
}

function withQuestionMark(search: URLSearchParams): string {
  const qs = search.toString();
  return qs ? `?${qs}` : "";
}

/** 기본값을 뺀 목록 주소 (예: /shopping?q=오일킹&type=linear). 모두 기본값이면 /shopping */
export function shoppingListHref(query: ShoppingListQuery): string {
  const search = new URLSearchParams();
  if (query.q) search.set("q", query.q);
  if (query.type !== "all") search.set("type", query.type);
  if (query.silent) search.set("silent", "1");
  if (query.magnetic) search.set("magnetic", "1");
  if (query.stock) search.set("stock", "1");
  query.brands.forEach((brand) => search.append("brand", brand));
  query.shops.forEach((shop) => search.append("shop", shop));
  if (query.sort !== "brand") search.set("sort", query.sort);
  return `/shopping${withQuestionMark(search)}`;
}

/** 백엔드 목록 호출의 쿼리. stock은 inStock이 된다 */
export function shoppingApiSearch(query: ShoppingListQuery): URLSearchParams {
  const search = new URLSearchParams();
  if (query.q) search.set("q", query.q);
  search.set("type", query.type);
  if (query.silent) search.set("silent", "true");
  if (query.magnetic) search.set("magnetic", "true");
  if (query.stock) search.set("inStock", "true");
  query.brands.forEach((brand) => search.append("brand", brand));
  query.shops.forEach((shop) => search.append("shop", shop));
  search.set("sort", query.sort);
  return search;
}

export function isProductKey(key: string): boolean {
  return /^[a-z0-9]+(?:-[a-z0-9]+)*$/.test(key);
}

export function productHref(key: string): string {
  return `/shopping/${key}`;
}
