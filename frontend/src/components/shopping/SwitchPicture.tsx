"use client";

import Image from "next/image";
import { useState } from "react";
import styles from "./SwitchPicture.module.css";

/**
 * 스위치 사진. 목록 타일과 상세가 크기만 달리해 쓴다. 사진(src)이 없거나 읽지 못하면 선 그림과 "사진 준비 중"을 보인다.
 * 사진은 백엔드가 만든 축소본만 쓰고 몰 원본으로 바꾸지 않는다(설계 6.1). credit이 있으면 사진을 가져온 몰 이름을 사진 위에 작게 쓴다.
 */
export default function SwitchPicture({
  size,
  src = null,
  alt = "",
  credit = null,
}: {
  size: "tile" | "detail";
  src?: string | null;
  alt?: string;
  credit?: string | null;
}) {
  const [failedSrc, setFailedSrc] = useState<string | null>(null);
  const sizeClass = size === "detail" ? styles.detail : "";

  if (src && failedSrc !== src) {
    return (
      <div className={`${styles.picture} ${styles.photo} ${sizeClass}`}>
        <Image
          src={src}
          alt={alt}
          fill
          sizes={size === "detail" ? "(max-width: 720px) 100vw, 360px" : "(max-width: 720px) 50vw, 300px"}
          className={styles.image}
          onError={() => setFailedSrc(src)}
        />
        {credit && <span className={styles.credit}>사진 · {credit}</span>}
      </div>
    );
  }

  return (
    <div className={`${styles.picture} ${sizeClass}`}>
      <svg
        className={styles.drawing}
        viewBox="0 0 72 72"
        fill="none"
        stroke="currentColor"
        strokeWidth="2"
        strokeLinecap="round"
        strokeLinejoin="round"
        aria-hidden="true"
      >
        <rect x="14" y="30" width="44" height="22" rx="3" />
        <path d="M18 30 L22 20 H50 L54 30" />
        <path d="M31 20 V12 H41 V20" />
        <path d="M28 52 V58 M44 52 V58" />
      </svg>
      <span className={styles.note}>사진 준비 중</span>
    </div>
  );
}
