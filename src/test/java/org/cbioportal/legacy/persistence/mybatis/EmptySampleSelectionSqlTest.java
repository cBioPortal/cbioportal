package org.cbioportal.legacy.persistence.mybatis;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * An empty list of samples selects no samples. Without a condition for it, the queries return the
 * rows of every study. Rendering the SQL needs no database.
 */
public class EmptySampleSelectionSqlTest {

  private static final String LEGACY_MAPPERS = "org/cbioportal/legacy/persistence/mybatis/";
  private static final List<String> MAPPERS =
      List.of(
          LEGACY_MAPPERS + "GeneMapper.xml",
          LEGACY_MAPPERS + "PatientMapper.xml",
          LEGACY_MAPPERS + "SampleMapper.xml",
          LEGACY_MAPPERS + "TreatmentMapper.xml",
          LEGACY_MAPPERS + "ClinicalAttributeMapper.xml",
          LEGACY_MAPPERS + "ClinicalEventMapper.xml",
          LEGACY_MAPPERS + "NamespaceMapper.xml",
          LEGACY_MAPPERS + "DiscreteCopyNumberMapper.xml",
          "mappers/clickhouse/studyview/ClickhouseStudyViewFilterMapper.xml",
          "mappers/clickhouse/sample/ClickhouseSampleMapper.xml");

  private static final String LEGACY = "org.cbioportal.legacy.persistence.mybatis.";
  private static final String COLUMN_STORE =
      "org.cbioportal.infrastructure.repository.clickhouse.sample.ClickhouseSampleMapper.";
  private static final List<String> STATEMENTS =
      List.of(
          LEGACY + "SampleMapper.getSamples",
          LEGACY + "SampleMapper.getMetaSamples",
          LEGACY + "TreatmentMapper.getAllTreatments",
          LEGACY + "TreatmentMapper.getAllSamples",
          LEGACY + "TreatmentMapper.getAllShallowSamples",
          LEGACY + "ClinicalAttributeMapper.getClinicalAttributeCountsBySampleIds",
          LEGACY + "ClinicalEventMapper.getSamplesOfPatientsPerEventType",
          LEGACY + "NamespaceMapper.getNamespaceDataCounts",
          LEGACY + "DiscreteCopyNumberMapper.getDiscreteCopyNumbersInMultipleMolecularProfiles",
          COLUMN_STORE + "getSamples",
          COLUMN_STORE + "getSummarySamples",
          COLUMN_STORE + "getDetailedSamples",
          COLUMN_STORE + "getMetaSamples");

  private static final Configuration configuration = new Configuration();

  @BeforeClass
  public static void parseMappers() throws IOException {
    for (String mapper : MAPPERS) {
      try (InputStream mapperXml = Resources.getResourceAsStream(mapper)) {
        new XMLMapperBuilder(mapperXml, configuration, mapper, configuration.getSqlFragments())
            .parse();
      }
    }
  }

  @Test
  public void emptySelectionMatchesNothing() {
    for (String statement : STATEMENTS) {
      assertThat(render(statement, List.of(), List.of())).as(statement).contains("WHERE FALSE");
    }
  }

  @Test
  public void selectedSamplesAreStillMatched() {
    for (String statement : STATEMENTS) {
      assertThat(render(statement, List.of("study"), List.of("S-1")))
          .as(statement)
          .containsPattern("(?i)stable_id IN \\(")
          .doesNotContain("FALSE");
      assertThat(render(statement, List.of("study_a", "study_b"), List.of("S-1", "S-1")))
          .as(statement)
          .containsPattern("(?i)WHERE concat\\(")
          .doesNotContain("FALSE");
    }
  }

  private static String render(String statement, List<String> studyIds, List<String> sampleIds) {
    Map<String, Object> parameters = new HashMap<>();
    parameters.put("studyIds", studyIds);
    parameters.put("sampleIds", sampleIds);
    parameters.put("molecularProfileIds", studyIds);
    parameters.put("entrezGeneIds", List.of());
    parameters.put("alterationTypes", List.of());
    parameters.put("patientId", null);
    parameters.put("keyword", null);
    parameters.put("key", "AGENT");
    parameters.put("projection", "SUMMARY");
    parameters.put("outerKey", "outer");
    parameters.put("innerKey", "inner");
    parameters.put("limit", null);
    parameters.put("offset", null);
    parameters.put("sortBy", null);
    parameters.put("direction", null);
    return configuration
        .getMappedStatement(statement)
        .getBoundSql(parameters)
        .getSql()
        .replaceAll("\\s+", " ");
  }
}
