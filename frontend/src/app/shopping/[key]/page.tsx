import type { Metadata } from "next";
import { notFound, permanentRedirect, unstable_rethrow } from "next/navigation";
import Link from "next/link";
import { Suspense } from "react";
import LoadFailed from "@/components/LoadFailed";
import OfferCard from "@/components/shopping/OfferCard";
import SwitchPicture from "@/components/shopping/SwitchPicture";
import { getSwitchForPage, type SwitchDetail as SwitchDetailData } from "@/lib/api";
import { shoppingMetadata } from "@/lib/seo";
import { switchTags } from "@/lib/shoppingFormat";
import { isProductKey, productHref } from "@/lib/shoppingQuery";
import styles from "./page.module.css";

export async function generateMetadata({ params }: PageProps<"/shopping/[key]">): Promise<Metadata> {
  const key = (await params).key;
  if (!isProductKey(key)) notFound();

  let detail: SwitchDetailData | null;
  try {
    detail = await getSwitchForPage(key);
  } catch (err) {
    unstable_rethrow(err);
    // 잠깐의 장애로 색인이 빠지지 않게 robots는 넣지 않는다. 오류는 본문이 남긴다
    return { alternates: { canonical: `/shopping/${key}` } };
  }
  if (!detail) notFound();
  if (detail.key !== key) permanentRedirect(productHref(detail.key));
  return shoppingMetadata(detail);
}

export default function SwitchDetailPage({ params }: PageProps<"/shopping/[key]">) {
  return (
    <Suspense fallback={<p className={styles.loading}>가격을 불러오는 중이에요</p>}>
      <SwitchDetail params={params} />
    </Suspense>
  );
}

/** "2026-12-12" → "12월 12일" */
function monthDay(date: string): string {
  const [, month, day] = date.split("-");
  return `${Number(month)}월 ${Number(day)}일`;
}

async function SwitchDetail({ params }: Pick<PageProps<"/shopping/[key]">, "params">) {
  const key = (await params).key;
  if (!isProductKey(key)) notFound();

  let detail: SwitchDetailData | null;
  try {
    detail = await getSwitchForPage(key);
  } catch (err) {
    unstable_rethrow(err);
    console.error(err);
    return (
      <LoadFailed>
        {/* 같은 주소를 새로 열어 다시 불러온다 */}
        <a href={productHref(key)} className="outline-button">
          다시 시도
        </a>
      </LoadFailed>
    );
  }
  if (!detail) notFound();
  if (detail.key !== key) permanentRedirect(productHref(detail.key));

  const tags = switchTags(detail.switchType, detail.silent, detail.magnetic);
  const otherNames = [detail.nameEn, ...detail.aliases].filter((name): name is string => Boolean(name));

  return (
    <div className={styles.detail}>
      <div>
        <Link href="/shopping" className="outline-button">
          목록으로
        </Link>
      </div>

      <section className={styles.top}>
        <div className={styles.picture}>
          <SwitchPicture
            size="detail"
            src={detail.imageUrl}
            alt={`${detail.brand} ${detail.nameKo}`}
            credit={detail.imageShopLabel}
          />
        </div>
        <div className={styles.info}>
          <div className={styles.names}>
            <span className={styles.brand}>{detail.brand}</span>
            <h1 className={styles.title}>{detail.nameKo}</h1>
            {otherNames.length > 0 && <p className={styles.aka}>다른 이름: {otherNames.join(", ")}</p>}
          </div>
          {tags.length > 0 && (
            <div className={styles.tags}>
              {tags.map((tag) => (
                <span key={tag} className={styles.tag}>
                  {tag}
                </span>
              ))}
            </div>
          )}
          {detail.lowestUnitPrice !== null && (
            <div className={styles.lowest}>
              <span className={styles.lowestLabel}>최저 개당 가격</span>
              <p className={styles.lowestPrice}>
                <strong className={styles.lowestAmount}>{detail.lowestUnitPrice.toLocaleString("en-US")}원</strong>
                {detail.lowestPackQuantity !== null && (
                  <span className={styles.lowestPack}>{detail.lowestPackQuantity}개 묶음</span>
                )}
              </p>
              <p className={styles.lowestShops}>{detail.lowestShops.join(", ")}</p>
            </div>
          )}
          <p className={styles.summary}>
            판매 {detail.shopCount}곳 · 판매 단위 {detail.offers.length}개
            {detail.checkedOn && (
              <>
                {" · "}
                <span className={styles.checked}>{monthDay(detail.checkedOn)} 확인</span>
              </>
            )}
          </p>
        </div>
      </section>

      <section className={styles.compare}>
        <div className={styles.compareHead}>
          <h2 className={styles.compareTitle}>가격 비교</h2>
          <span className={styles.compareSub}>{detail.offers.length}개 · 개당 가격 낮은 순</span>
        </div>
        {detail.offers.length > 0 ? (
          <ul className={styles.offers}>
            {detail.offers.map((offer) => (
              <OfferCard key={offer.listingId} offer={offer} />
            ))}
          </ul>
        ) : (
          <p className={styles.none}>지금 파는 몰이 없어요</p>
        )}
        <ul className={styles.notes}>
          <li>가격은 몰 목록에 표시된 값이에요. 옵션에 따라 달라질 수 있어요.</li>
          <li>확인한 지 14일이 넘은 가격은 흐리게 보여요.</li>
          <li>사러 가기는 새 탭에서 몰 상품 페이지를 열어요.</li>
        </ul>
      </section>
    </div>
  );
}
