import Form from "next/form";
import Link from "next/link";
import { connection } from "next/server";
import { Suspense } from "react";
import { getCachedShoppingList } from "@/lib/cachedApi";
import { SHOPPING_LIST_INFO } from "@/lib/format";
import { parseShoppingListQuery, shoppingApiSearch, shoppingListHref, type ShoppingListQuery } from "@/lib/shoppingQuery";
import LoadFailed from "../LoadFailed";
import SearchBeacon from "./SearchBeacon";
import ShoppingFilterBar from "./ShoppingFilterBar";
import SwitchGrid from "./SwitchGrid";
import styles from "./ShoppingListPage.module.css";

type SearchParams = PageProps<"/shopping">["searchParams"];

/** 부품 가격 목록 화면(/shopping). 제목·설명은 바로 그리고, 검색·필터와 타일은 주소의 쿼리를 읽은 뒤 그린다 */
export default function ShoppingListPage({ searchParams }: { searchParams: SearchParams }) {
  return (
    <div className={styles.page}>
      <Suspense fallback={<Head checkedOn={null} />}>
        <ShoppingList searchParams={searchParams} />
      </Suspense>
    </div>
  );
}

/** "2026-12-12" → "12월 12일" */
function formatCheckedOn(date: string): string {
  const [, month, day] = date.split("-");
  return `${Number(month)}월 ${Number(day)}일`;
}

function Head({ checkedOn }: { checkedOn: string | null }) {
  return (
    <div className={styles.head}>
      <h1 className={styles.title}>{SHOPPING_LIST_INFO.title}</h1>
      <p className={styles.desc}>{SHOPPING_LIST_INFO.desc}</p>
      {checkedOn && <p className={styles.checked}>{formatCheckedOn(checkedOn)} 확인 · 가격은 몰 목록에 표시된 값이에요</p>}
    </div>
  );
}

/** 검색 칸. 지금 필터·정렬은 숨은 입력으로 싣는다 */
function SearchBox({ query }: { query: ShoppingListQuery }) {
  const hidden: [string, string][] = [];
  if (query.type !== "all") hidden.push(["type", query.type]);
  if (query.silent) hidden.push(["silent", "1"]);
  if (query.magnetic) hidden.push(["magnetic", "1"]);
  if (query.stock) hidden.push(["stock", "1"]);
  query.brands.forEach((brand) => hidden.push(["brand", brand]));
  query.shops.forEach((shop) => hidden.push(["shop", shop]));
  if (query.sort !== "brand") hidden.push(["sort", query.sort]);
  return (
    <Form action="/shopping" className={styles.search} key={query.q}>
      <label className={styles.searchLabel}>
        <span className={styles.searchText}>스위치 찾기</span>
        <input
          type="search"
          name="q"
          defaultValue={query.q}
          placeholder="이름이나 브랜드 (오일킹, Gateron …)"
          className={styles.searchInput}
        />
      </label>
      {hidden.map(([name, value]) => (
        <input key={`${name}:${value}`} type="hidden" name={name} value={value} />
      ))}
    </Form>
  );
}

async function ShoppingList({ searchParams }: { searchParams: SearchParams }) {
  const query = parseShoppingListQuery(await searchParams);
  const list = await getCachedShoppingList(shoppingApiSearch(query).toString());
  if (!list) {
    // 오류 안내는 요청 때만 그려 정적 셸·재생성 결과·브라우저 캐시에 남지 않게 한다
    await connection();
    return (
      <>
        <Head checkedOn={null} />
        <LoadFailed>
          {/* 같은 목록 주소를 새로 열어 다시 불러온다 */}
          <a href={shoppingListHref(query)} className="outline-button">
            다시 시도
          </a>
        </LoadFailed>
      </>
    );
  }
  const listHref = shoppingListHref(query);
  return (
    <>
      <Head checkedOn={list.checkedOn} />
      <SearchBox query={query} />
      <ShoppingFilterBar query={query} brands={list.brands} shops={list.shops} />
      {query.q && <SearchBeacon q={query.q} results={list.items.length} />}
      {list.items.length === 0 ? (
        <div className={styles.empty}>
          <p>찾는 스위치가 없어요</p>
          <Link href="/shopping" className="outline-button">
            필터 지우기
          </Link>
        </div>
      ) : (
        // 필터·정렬이 바뀌면 처음 한 묶음부터 다시 그린다
        <SwitchGrid key={listHref} tiles={list.items} listHref={listHref} />
      )}
    </>
  );
}
