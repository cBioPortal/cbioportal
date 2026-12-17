package org.cbioportal.infrastructure.repository.clickhouse.studyview;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.cbioportal.domain.studyview.StudyViewFilterFactory;
import org.cbioportal.legacy.model.CNA;
import org.cbioportal.legacy.model.GeneFilter;
import org.cbioportal.legacy.model.GeneFilterQuery;
import org.cbioportal.legacy.web.parameter.StudyViewFilter;
import org.junit.Test;

/** Renders the SQL of a study view gene filter, which needs no database. */
public class GeneFilterSqlTest {

  private static final String MAPPER =
      "mappers/clickhouse/studyview/ClickhouseStudyViewFilterMapper.xml";

  /**
   * AND binds tighter than OR, so without brackets around all alterations the second one would
   * match in any gene.
   */
  @Test
  public void alterationsOfAGeneAreGrouped() throws IOException {
    String sql = renderGeneFilter(List.of(CNA.AMP, CNA.HOMDEL));

    assertThat(sql)
        .contains("hugo_gene_symbol = ? AND ( cna_alteration = ? OR cna_alteration = ? )");
  }

  private static String renderGeneFilter(List<CNA> alterations) throws IOException {
    Configuration configuration = new Configuration();
    try (InputStream mapperXml = Resources.getResourceAsStream(MAPPER)) {
      new XMLMapperBuilder(mapperXml, configuration, MAPPER, configuration.getSqlFragments())
          .parse();
    }
    String select =
        """
        <?xml version="1.0" encoding="UTF-8"?>
        <!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN" "http://mybatis.org/dtd/mybatis-3-mapper.dtd">
        <mapper namespace="test">
          <select id="renderGeneFilter" resultType="string">
            <include refid="%s.sampleUniqueIdsFromStudyViewFilter"/>
          </select>
        </mapper>
        """
            .formatted(ClickhouseStudyViewFilterMapper.class.getName());
    new XMLMapperBuilder(
            new ByteArrayInputStream(select.getBytes(StandardCharsets.UTF_8)),
            configuration,
            "GeneFilterSqlTest",
            configuration.getSqlFragments())
        .parse();

    Map<String, Object> parameters = new HashMap<>();
    parameters.put(
        "studyViewFilterContext",
        StudyViewFilterFactory.make(createFilter(alterations), List.of(), List.of("study"), null));
    return configuration
        .getMappedStatement("test.renderGeneFilter")
        .getBoundSql(parameters)
        .getSql()
        .replaceAll("\\s+", " ");
  }

  private static StudyViewFilter createFilter(List<CNA> alterations) {
    GeneFilterQuery query = new GeneFilterQuery();
    query.setHugoGeneSymbol("TP53");
    query.setAlterations(alterations);
    GeneFilter geneFilter = new GeneFilter();
    geneFilter.setMolecularProfileIds(Set.of("study_cna"));
    geneFilter.setGeneQueries(List.of(List.of(query)));
    StudyViewFilter filter = new StudyViewFilter();
    filter.setStudyIds(List.of("study"));
    filter.setGeneFilters(List.of(geneFilter));
    return filter;
  }
}
