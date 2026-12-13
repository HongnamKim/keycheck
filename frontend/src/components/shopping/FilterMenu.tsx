"use client";

import { useEffect, useRef } from "react";
import styles from "./ShoppingFilterBar.module.css";

/** 브랜드·판매 몰 상자. 열려 있을 때 상자 바깥을 누르면 닫는다 */
export default function FilterMenu({
  summary,
  on,
  children,
}: {
  summary: string;
  on: boolean;
  children: React.ReactNode;
}) {
  const ref = useRef<HTMLDetailsElement>(null);

  useEffect(() => {
    const close = (event: PointerEvent) => {
      const menu = ref.current;
      if (menu?.open && event.target instanceof Node && !menu.contains(event.target)) {
        menu.open = false;
      }
    };
    document.addEventListener("pointerdown", close);
    return () => document.removeEventListener("pointerdown", close);
  }, []);

  return (
    <details className={styles.menu} ref={ref}>
      <summary className={`${styles.chip} ${on ? styles.on : ""}`}>{summary}</summary>
      {children}
    </details>
  );
}
