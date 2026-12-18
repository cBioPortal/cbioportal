package org.cbioportal.application.rest.mapper;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.Locale;
import org.mapstruct.Named;

public final class StudyImportDateFormatter {
  private static final DateTimeFormatter FORMATTER =
      DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT).withZone(ZoneOffset.UTC);

  private StudyImportDateFormatter() {}

  @Named("formatImportDate")
  public static String formatImportDate(Date date) {
    if (date == null) {
      return null;
    }

    return FORMATTER.format(Instant.ofEpochMilli(date.getTime()));
  }
}
