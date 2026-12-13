package com.keycheck.shopping.scheduler;

import com.keycheck.shopping.service.ShopImageWorker;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 실제 몰 이미지 호스트와 저장소(R2)에 요청하므로 geekhack 축소본과 같은 스위치(keycheck.thumbnail.enabled=true)일 때만 같은
 * interval마다 판매글 사진을 하나씩 만든다. 저장소 설정이 없으면 아무것도 하지 않는다(경고는 ThumbnailScheduler가 남긴다).
 */
@Component
@ConditionalOnProperty(name = "keycheck.thumbnail.enabled", havingValue = "true")
public class ShopImageScheduler {
  private final ShopImageWorker worker;

  public ShopImageScheduler(ObjectProvider<ShopImageWorker> worker) {
    this.worker = worker.getIfAvailable();
  }

  @Scheduled(fixedDelayString = "${keycheck.thumbnail.interval}")
  public void run() {
    if (worker != null) {
      worker.makeNext();
    }
  }
}
