"use client";

import { useEffect, useEffectEvent, useRef, useState, type MouseEvent } from "react";
import type { SwitchTile as SwitchTileData } from "@/lib/api";
import { otherSnapshotKeys, readGridSnapshot, snapshotKey, type GridSnapshot } from "@/lib/feed";
import { SHOPPING_PAGE_SIZE } from "@/lib/shoppingQuery";
import SwitchTile from "./SwitchTile";
import styles from "./ShoppingListPage.module.css";

/** 끝에 닿기 전에 미리 다음 타일을 그리기 시작하는 여유 */
const PRELOAD_MARGIN = "800px 0px";

interface View {
  /** 그린 타일 수 */
  count: number;
}

/**
 * 부품 가격 목록의 타일 격자(무한 스크롤). 서버가 받은 목록 전체를 받아 처음에는 한 묶음만 그리고,
 * 끝의 감시 요소가 보이면 한 묶음씩 더 그린다(더 받는 요청은 없다).
 * 타일을 누를 때 그린 개수와 스크롤 위치를 목록 주소별로 sessionStorage에 남기고, 상세에서 돌아오면 한 번 이어서 보여준다.
 * 저장본 키와 지우는 규칙은 PostFeed·SaleFeed와 같다(헤더 메뉴로 들어오면 처음부터).
 * 필터·정렬이 바뀌면 부르는 쪽이 목록 주소를 key로 주어 처음부터 다시 그린다.
 */
export default function SwitchGrid({ tiles, listHref }: { tiles: SwitchTileData[]; listHref: string }) {
  const [view, setView] = useState<View>({ count: SHOPPING_PAGE_SIZE });
  const key = snapshotKey(listHref);
  /** 저장본을 쓸지 정하기 전에는 더 그리지 않는다. 그 사이 늘린 개수가 되돌린 목록을 덮지 않게 한다 */
  const [restoreChecked, setRestoreChecked] = useState(false);
  const sentinelRef = useRef<HTMLDivElement>(null);
  const mountedRef = useRef(false);
  /** 저장본으로 바꾼 목록과, 그것이 그려진 뒤 옮겨 갈 스크롤 위치 */
  const pendingRef = useRef<{ view: View; scrollY: number } | null>(null);
  const hasMore = view.count < tiles.length;

  function save(e: MouseEvent<HTMLDivElement>) {
    // 같은 탭에서 상세로 넘어가는 클릭만 남긴다. 새 탭으로 여는 클릭이나 타일 사이 빈 곳 클릭은 목록을 떠나지 않는다
    if (e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
    if (!(e.target instanceof Element) || !e.target.closest("a[href]")) return;
    const snapshot: GridSnapshot = { count: view.count, scrollY: window.scrollY, savedAt: Date.now() };
    try {
      sessionStorage.setItem(key, JSON.stringify(snapshot));
    } catch {
      // 저장하지 못하면 돌아왔을 때 처음부터 보여준다
    }
  }

  const forgetSnapshot = useEffectEvent(() => {
    try {
      sessionStorage.removeItem(key);
    } catch {
      // 지우지 못하면 30분 뒤 저절로 버려진다
    }
  });

  // 저장본으로 늘린 타일이 화면에 그려진 뒤에 스크롤해야 페이지 높이가 모자라 위치가 잘리지 않는다
  useEffect(() => {
    const pending = pendingRef.current;
    if (!pending || pending.view !== view) return;
    pendingRef.current = null;
    window.scrollTo(0, pending.scrollY);
    forgetSnapshot();
  }, [view]);

  // 상세에서 돌아왔으면 저장본을 한 번 쓰고 지운다(위치를 되돌린 뒤 지워, 개발 모드의 효과 재실행에도 안전하다).
  // 처음 그릴 때는 그린 개수를 저장본으로 바꾸고, 숨겨 두었던 목록이 다시 보일 때는 목록이 남아 있어 위치만 되돌린다.
  useEffect(() => {
    const firstMount = !mountedRef.current;
    mountedRef.current = true;
    // 이 효과가 끝나면 저장본을 쓸지 정해진다. 바꾼 개수와 함께 그려진 뒤에 감시를 시작한다
    if (firstMount) setRestoreChecked(true);
    let snapshot: GridSnapshot | null = null;
    try {
      for (const k of otherSnapshotKeys(Object.keys(sessionStorage), key)) sessionStorage.removeItem(k);
      snapshot = readGridSnapshot(sessionStorage.getItem(key), Date.now());
    } catch {
      // 읽지 못하면 첫 묶음부터
    }
    if (!snapshot || pendingRef.current) return;
    if (firstMount) {
      // sessionStorage는 하이드레이션 뒤에만 읽을 수 있어 효과 안에서 바꾼다
      const restored = { count: Math.max(SHOPPING_PAGE_SIZE, snapshot.count) };
      pendingRef.current = { view: restored, scrollY: snapshot.scrollY };
      setView(restored);
      return;
    }
    const { scrollY } = snapshot;
    const frame = requestAnimationFrame(() => {
      window.scrollTo(0, scrollY);
      forgetSnapshot();
    });
    return () => cancelAnimationFrame(frame);
  }, [key]);

  // 감시 요소가 여유 범위 안에 들어오면 한 묶음 더 그린다.
  // 그린 뒤에도 아직 보이면 새 관찰이 곧바로 한 묶음 더 그린다.
  useEffect(() => {
    const sentinel = sentinelRef.current;
    if (!restoreChecked || !hasMore || !sentinel) return;
    const observer = new IntersectionObserver(
      (entries) => {
        if (!entries.some((e) => e.isIntersecting)) return;
        observer.disconnect();
        setView((v) => ({ count: v.count + SHOPPING_PAGE_SIZE }));
      },
      { rootMargin: PRELOAD_MARGIN },
    );
    observer.observe(sentinel);
    return () => observer.disconnect();
  }, [view, restoreChecked, hasMore]);

  return (
    <>
      {/* 타일을 누르는 순간의 개수와 위치를 남긴다 */}
      <div className={styles.grid} onClickCapture={save}>
        {tiles.slice(0, view.count).map((tile) => (
          <SwitchTile key={tile.key} tile={tile} />
        ))}
      </div>
      {hasMore && <div ref={sentinelRef} className={styles.sentinel} aria-hidden="true" />}
    </>
  );
}
