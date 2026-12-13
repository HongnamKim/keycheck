import type { Offer, StockStatus } from "@/lib/api";
import { formatCheckedDay, formatWon, offerSubPrice } from "@/lib/shoppingFormat";
import BuyLink from "./BuyLink";
import styles from "./OfferCard.module.css";

const STOCK_LABELS: Record<StockStatus, string> = {
  ON_SALE: "판매 중",
  LOW_STOCK: "재고 적음",
  SOLD_OUT: "품절",
};

/** 몰별 가격 한 건. 데스크톱은 한 줄, 휴대폰은 따로 쌓이는 카드 (배치는 CSS grid 영역이 바꾼다) */
export default function OfferCard({ offer }: { offer: Offer }) {
  const soldOut = offer.stockStatus === "SOLD_OUT";
  const showUnit = offer.unitPriceKrw !== null;
  return (
    <li className={`${styles.card} ${soldOut || offer.stale ? styles.dim : ""}`}>
      <div className={styles.shop}>
        <span className={styles.shopName}>
          <strong className={styles.shopLabel}>{offer.shopLabel}</strong>
          {offer.channelLabel && <span className={styles.channel}>{offer.channelLabel}</span>}
        </span>
        {(offer.variantNote || offer.multiSwitch) && (
          <span className={styles.notes}>
            {offer.variantNote && <span className={styles.variant}>{offer.variantNote}</span>}
            {offer.multiSwitch && <span className={styles.chip}>여러 스위치 중 선택</span>}
          </span>
        )}
      </div>
      <div className={styles.price}>
        <span className={styles.main}>
          {offer.cheapest && <span className={styles.cheapest}>최저</span>}
          {showUnit ? (
            <span className={styles.unit}>
              <span className={styles.unitLabel}>개당</span>
              <strong className={styles.amount}>{formatWon(offer.unitPriceKrw!)}</strong>
            </span>
          ) : (
            <strong className={styles.amount}>{formatWon(offer.priceKrw)}</strong>
          )}
        </span>
        <span className={styles.subPrice}>{offerSubPrice(offer)}</span>
      </div>
      <div className={styles.status}>
        <span>
          <span className={offer.stockStatus === "LOW_STOCK" ? styles.low : styles.stock}>
            {STOCK_LABELS[offer.stockStatus]}
          </span>
          {" · "}
          <span className={styles.checked}>{formatCheckedDay(offer.checkedOn)} 확인</span>
        </span>
        {offer.stale && <span className={styles.staleNote}>가격이 바뀌었을 수 있어요</span>}
      </div>
      <div className={styles.buyArea}>
        <BuyLink listingId={offer.listingId} url={offer.url} />
      </div>
    </li>
  );
}
