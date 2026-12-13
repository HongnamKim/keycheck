package com.keycheck.shopping.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

/** 여러 몰이 파는 같은 스위치를 묶는 상품 */
@Entity
@Getter
@Table(name = "shop_product")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(length = 100)
  private String productKey;

  @Column(length = 100)
  private String brand;

  @Column(length = 200)
  private String nameKo;

  @Column(length = 200)
  private String nameEn;

  @JdbcTypeCode(SqlTypes.JSON)
  private List<String> aliases;

  @Enumerated(EnumType.STRING)
  @Column(length = 20)
  private SwitchType switchType;

  private boolean silent;

  private boolean magnetic;

  /** 다른 상품에 합쳐졌으면 합쳐진 곳의 상품 키 */
  @Column(length = 100)
  private String mergedInto;

  @CreationTimestamp private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;

  public static Product create(
      String productKey,
      String brand,
      String nameKo,
      String nameEn,
      List<String> aliases,
      SwitchType switchType,
      boolean silent,
      boolean magnetic,
      String mergedInto) {
    Product product = new Product();
    product.productKey = productKey;
    product.update(brand, nameKo, nameEn, aliases, switchType, silent, magnetic, mergedInto);
    return product;
  }

  public void update(
      String brand,
      String nameKo,
      String nameEn,
      List<String> aliases,
      SwitchType switchType,
      boolean silent,
      boolean magnetic,
      String mergedInto) {
    this.brand = brand;
    this.nameKo = nameKo;
    this.nameEn = nameEn;
    this.aliases = aliases;
    this.switchType = switchType;
    this.silent = silent;
    this.magnetic = magnetic;
    this.mergedInto = mergedInto;
  }
}
