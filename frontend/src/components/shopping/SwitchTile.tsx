import Link from "next/link";
import type { SwitchTile as SwitchTileData } from "@/lib/api";
import { switchTags, tilePrice, tileSubLine } from "@/lib/shoppingFormat";
import { productHref } from "@/lib/shoppingQuery";
import SwitchPicture from "./SwitchPicture";
import styles from "./SwitchTile.module.css";

/** 목록의 스위치 한 칸. 칸 전체가 상세로 가는 링크 하나다 */
export default function SwitchTile({ tile }: { tile: SwitchTileData }) {
  const soldOut = tile.priceKind === "SOLD_OUT";
  const tags = switchTags(tile.switchType, tile.silent, tile.magnetic);
  const price = tilePrice(tile);
  return (
    <Link href={productHref(tile.key)} className={`${styles.tile} ${soldOut ? styles.soldOut : ""}`}>
      <div className={styles.photo}>
        <SwitchPicture size="tile" src={tile.imageUrl} alt={`${tile.brand} ${tile.nameKo}`} />
        {soldOut ? (
          <span className={`${styles.badge} ${styles.soldOutBadge}`}>품절</span>
        ) : tile.shopCount >= 2 ? (
          <span className={`${styles.badge} ${styles.compareBadge}`}>{tile.shopCount}곳 비교</span>
        ) : null}
      </div>
      <div className={styles.body}>
        <span className={styles.brand}>{tile.brand}</span>
        <h2 className={styles.name}>{tile.nameKo}</h2>
        {tags.length > 0 && <span className={styles.sub}>{tags.join(" · ")}</span>}
        {price.amount !== null && (
          <p className={`${styles.price} ${price.muted ? styles.mutedPrice : ""}`}>
            <span className={styles.sub}>{price.label}</span>
            <strong className={styles.amount}>{price.amount}</strong>
            {price.suffix && <span className={styles.sub}>{price.suffix}</span>}
          </p>
        )}
        {price.note !== null && <p className={styles.priceText}>{price.note}</p>}
        <span className={styles.sub}>{tileSubLine(tile)}</span>
      </div>
    </Link>
  );
}
