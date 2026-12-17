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

/** Renders the SQL of the timeline queries that select patients, which needs no database. */
public class ClinicalEventMapperSqlTest {

  private static final String MAPPER =
      "org/cbioportal/legacy/persistence/mybatis/ClinicalEventMapper.xml";
  private static final List<String> STATEMENTS =
      List.of(
          "getTimelineEvents",
          "getClinicalEventsMeta",
          "getPatientsDistinctClinicalEventInStudies");

  private static final Configuration configuration = new Configuration();

  @BeforeClass
  public static void parseMapper() throws IOException {
    try (InputStream mapperXml = Resources.getResourceAsStream(MAPPER)) {
      new XMLMapperBuilder(mapperXml, configuration, MAPPER, configuration.getSqlFragments())
          .parse();
    }
  }

  @Test
  public void selectsSeveralPatientsOfOneStudy() {
    for (String statement : STATEMENTS) {
      assertThat(render(statement, List.of("study", "study"), List.of("P-1", "P-2")))
          .as(statement)
          .contains("cancer_study.cancer_study_identifier = ? AND patient.stable_id IN ( ? )");
    }
  }

  /** The patient id alone does not tell the two patients apart. */
  @Test
  public void selectsPatientsWithTheSameIdInBothStudies() {
    for (String statement : STATEMENTS) {
      assertThat(render(statement, List.of("study_a", "study_b"), List.of("P-1", "P-1")))
          .as(statement)
          .contains(
              "CONCAT(cancer_study.cancer_study_identifier, ':', patient.stable_id) IN ( ? )");
    }
  }

  @Test
  public void selectsNothingWithoutPatients() {
    for (String statement : STATEMENTS) {
      assertThat(render(statement, List.of(), List.of())).as(statement).contains("WHERE FALSE");
    }
  }

  private static String render(String statement, List<String> studyIds, List<String> patientIds) {
    Map<String, Object> parameters = new HashMap<>();
    parameters.put("studyIds", studyIds);
    parameters.put("patientIds", patientIds);
    parameters.put("clinicalEvents", List.of());
    return configuration
        .getMappedStatement(ClinicalEventMapper.class.getName() + "." + statement)
        .getBoundSql(parameters)
        .getSql()
        .replaceAll("\\s+", " ");
  }
}
