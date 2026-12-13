package com.keycheck.shopping.service;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.MappingIterator;
import tools.jackson.dataformat.csv.CsvMapper;
import tools.jackson.dataformat.csv.CsvReadFeature;
import tools.jackson.dataformat.csv.CsvSchema;

/** 머리글이 있는 CSV 파일 읽기·쓰기 */
public final class CsvTable {

  private static final CsvMapper MAPPER = CsvMapper.builder()
      .enable(CsvReadFeature.WRAP_AS_ARRAY)
      .build();

  private CsvTable() {
  }

  /** 첫 줄이 머리글이다. 모든 칸이 빈 줄은 건너뛴다. */
  public static List<Map<String, String>> read(Path file) {
    return readNumbered(file).stream().map(CsvRow::getValues).toList();
  }

  /** read와 같되, 건너뛴 빈 줄도 센 행 번호(머리글이 1행)를 함께 돌려준다. */
  static List<CsvRow> readNumbered(Path file) {
    if (!Files.isRegularFile(file)) {
      throw new IllegalArgumentException("파일이 없다: " + file.getFileName());
    }
    List<CsvRow> rows = new ArrayList<>();
    try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8);
        MappingIterator<String[]> lines = MAPPER.readerFor(String[].class).readValues(reader)) {
      List<String> header = null;
      int number = 1;
      while (lines.hasNext()) {
        String[] line = lines.next();
        if (header == null) {
          header = new ArrayList<>();
          for (String name : line) {
            header.add(name.replace("﻿", "").trim());
          }
          continue;
        }
        number++;
        Map<String, String> row = new LinkedHashMap<>();
        boolean empty = true;
        for (int i = 0; i < header.size(); i++) {
          String value = i < line.length && line[i] != null ? line[i].trim() : "";
          if (!value.isEmpty()) {
            empty = false;
          }
          row.put(header.get(i), value);
        }
        if (!empty) {
          rows.add(new CsvRow(number, row));
        }
      }
    } catch (IOException e) {
      throw new IllegalStateException("파일을 읽지 못했다: " + file.getFileName(), e);
    }
    return rows;
  }

  /** 한 줄의 칸 값과 그 줄의 행 번호 */
  @Getter
  @RequiredArgsConstructor
  static final class CsvRow {

    private final int number;
    private final Map<String, String> values;
  }

  /** UTF-8로 쓴다. 쉼표·따옴표·줄바꿈이 든 칸만 따옴표로 감싼다. */
  public static void write(Path file, List<String> header, List<List<String>> rows) {
    try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
      var sequence = MAPPER.writer(CsvSchema.emptySchema()).writeValues(writer);
      sequence.write(header);
      for (List<String> row : rows) {
        sequence.write(row);
      }
      sequence.close();
    } catch (IOException e) {
      throw new IllegalStateException("파일을 쓰지 못했다: " + file.getFileName(), e);
    }
  }
}
