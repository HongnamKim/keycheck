import { API_BASE_URL } from "./api";

function send(path: string, body: URLSearchParams): void {
  try {
    navigator.sendBeacon?.(`${API_BASE_URL}${path}`, body);
  } catch {
    // 집계용이라 실패해도 화면에는 영향이 없다
  }
}

export function sendClick(listingId: number): void {
  send("/api/shopping/clicks", new URLSearchParams({ listingId: String(listingId) }));
}

export function sendSearch(q: string, results: number): void {
  send("/api/shopping/searches", new URLSearchParams({ q, results: String(results) }));
}
