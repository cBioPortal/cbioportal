package org.cbioportal.application.rest.mapper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.time.Instant;
import java.util.Date;
import java.util.TimeZone;
import org.cbioportal.domain.cancerstudy.CancerStudyMetadata;
import org.cbioportal.legacy.model.CancerStudy;
import org.junit.Test;

public class CancerStudyMapperTest {

  private final CancerStudyMapper mapper = CancerStudyMapper.INSTANCE;
  private final CancerStudyMetadataMapper metadataMapper = CancerStudyMetadataMapper.INSTANCE;

  @Test
  public void mapsImportDatesInUtcRegardlessOfDefaultTimeZone() {
    TimeZone originalTimeZone = TimeZone.getDefault();

    try {
      for (String zone : new String[] {"UTC", "Asia/Kolkata", "America/New_York"}) {

        TimeZone.setDefault(TimeZone.getTimeZone(zone));

        assertImportDate(Date.from(Instant.parse("2011-12-18T13:17:17Z")), "2011-12-18 13:17:17");

        assertImportDate(Date.from(Instant.parse("2026-07-15T23:45:00Z")), "2026-07-15 23:45:00");
      }
    } finally {
      TimeZone.setDefault(originalTimeZone);
    }
  }

  @Test
  public void preservesNullImportDates() {
    CancerStudy study = new CancerStudy();
    CancerStudyMetadata metadata = createMetadata(null);

    assertNull(mapper.toDto(study).getImportDate());
    assertNull(mapper.toDto(metadata).getImportDate());
    assertNull(mapper.toDto(metadata, true).getImportDate());
    assertNull(metadataMapper.toDto(metadata).importDate());
    assertNull(metadataMapper.toDto(metadata, true).importDate());
  }

  @Test
  public void supportsSqlDateAndTimestamp() {
    long epochMillis = Instant.parse("2011-12-18T13:17:17Z").toEpochMilli();

    assertImportDate(new java.sql.Date(epochMillis), "2011-12-18 13:17:17");

    assertImportDate(new java.sql.Timestamp(epochMillis), "2011-12-18 13:17:17");
  }

  private void assertImportDate(Date date, String expected) {
    CancerStudy study = new CancerStudy();
    study.setImportDate(date);

    CancerStudyMetadata metadata = createMetadata(date);

    assertEquals(expected, mapper.toDto(study).getImportDate());
    assertEquals(expected, mapper.toDto(metadata).getImportDate());
    assertEquals(expected, mapper.toDto(metadata, true).getImportDate());
    assertEquals(expected, metadataMapper.toDto(metadata).importDate());
    assertEquals(expected, metadataMapper.toDto(metadata, true).importDate());
  }

  private CancerStudyMetadata createMetadata(Date importDate) {
    return new CancerStudyMetadata(
        1,
        "test_study",
        "brca",
        "Test Study",
        "Test Description",
        true,
        null,
        null,
        null,
        0,
        importDate,
        "hg19");
  }
}
