import type { Metadata } from "next";
import ShoppingListPage from "@/components/shopping/ShoppingListPage";
import { SHOPPING_LIST_INFO } from "@/lib/format";
import { siteOpenGraph } from "@/lib/seo";

// 검색·필터·정렬 주소(?q=&type=&sort= …)는 모두 /shopping으로 모은다
export const metadata: Metadata = {
  title: SHOPPING_LIST_INFO.title,
  description: SHOPPING_LIST_INFO.desc,
  alternates: { canonical: "/shopping" },
  openGraph: siteOpenGraph("/shopping"),
};

export default function ShoppingPage({ searchParams }: PageProps<"/shopping">) {
  return <ShoppingListPage searchParams={searchParams} />;
}
