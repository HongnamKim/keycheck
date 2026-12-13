"use client";

import { useEffect } from "react";
import { sendSearch } from "@/lib/shoppingBeacon";

/** 검색어로 연 목록이 마운트될 때 검색어와 결과 수를 한 번 집계한다. 화면에는 아무것도 그리지 않는다 */
export default function SearchBeacon({ q, results }: { q: string; results: number }) {
  useEffect(() => {
    sendSearch(q, results);
  }, [q, results]);
  return null;
}
