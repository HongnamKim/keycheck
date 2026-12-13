package com.keycheck.shopping.dto;

import com.keycheck.shopping.domain.SwitchType;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import java.util.List;

@Getter
@RequiredArgsConstructor
public class SheetProduct {
  private final String key;
  private final String brand;
  private final String nameKo;
  private final String nameEn;
  private final List<String> aliases;
  private final SwitchType switchType;
  private final boolean silent;
  private final boolean magnetic;
  private final String mergedInto;
}
