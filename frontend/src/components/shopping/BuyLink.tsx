"use client";

import { sendClick } from "@/lib/shoppingBeacon";
import styles from "./OfferCard.module.css";

/** 몰 상품 페이지로 가는 링크. 누를 때 클릭만 세고, 이동은 막지 않는다 */
export default function BuyLink({ listingId, url }: { listingId: number; url: string }) {
  return (
    <a href={url} target="_blank" rel="noopener" className={styles.buy} onClick={() => sendClick(listingId)}>
      사러 가기
      <svg width="14" height="14" viewBox="0 0 14 14" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
        <path d="M8 2 H12 V6" />
        <path d="M12 2 L6.5 7.5" />
        <path d="M10.5 8.5 V12 H2 V3.5 H5.5" />
      </svg>
      <span className="visually-hidden">(새 탭)</span>
    </a>
  );
}
