package org.cbioportal.application.file.export.repositories;

import java.util.List;
import java.util.stream.Stream;
import org.cbioportal.application.file.model.Gene;
import org.cbioportal.application.file.model.GenericEntityProperty;
import org.cbioportal.application.file.model.GeneticEntity;
import org.cbioportal.application.file.model.GeneticProfileData;
import org.cbioportal.application.file.utils.CloseableIterator;
import org.cbioportal.application.file.utils.StreamCloseableIterator;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

public class JdbcGeneticProfileDataExportRepository implements GeneticProfileDataRepository {

  private static final RowMapper<String> STRING_ROW_MAPPER = (rs, rowNum) -> rs.getString(1);

  private static final RowMapper<GeneticProfileData> PROFILE_DATA_ROW_MAPPER =
      (rs, rowNum) -> {
        String values = rs.getString(1); // 1: ga.values
        int geneticEntityId = rs.getInt(2); // 2: ga.genetic_entity_id
        String entityStableId = rs.getString(3); // 3: ge.stable_id
        String entityType = rs.getString(4); // 4: ge.entity_type
        int rawEntrez = rs.getInt(5); // 5: g.entrez_gene_id
        boolean hasGene = !rs.wasNull();
        String hugoSymbol = rs.getString(6); // 6: g.hugo_gene_symbol
        String geneType = rs.getString(7); // 7: g.type

        GeneticEntity entity = new GeneticEntity();
        entity.setGeneticEntityId(geneticEntityId);
        entity.setStableId(entityStableId);
        entity.setEntityType(entityType);

        Gene gene = null;
        if (hasGene) {
          gene = new Gene();
          gene.setEntrezGeneId(rawEntrez);
          gene.setHugoGeneSymbol(hugoSymbol);
          gene.setType(geneType);
        }

        GeneticProfileData data = new GeneticProfileData();
        data.setGeneticEntity(entity);
        data.setGene(gene);
        data.setCommaSeparatedValues(values);
        return data;
      };

  private static final RowMapper<GenericEntityProperty> ENTITY_PROPERTY_ROW_MAPPER =
      (rs, rowNum) -> {
        GenericEntityProperty prop = new GenericEntityProperty();
        prop.setGeneticEntityId(rs.getInt(1)); // 1: genetic_entity_id
        prop.setName(rs.getString(2)); // 2: name
        prop.setValue(rs.getString(3)); // 3: value
        return prop;
      };

  private final JdbcClient jdbcClient;

  public JdbcGeneticProfileDataExportRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<String> getSampleStableIds(String molecularProfileStableId) {
    String sql =
        """
        SELECT s.stable_id
        FROM (
            SELECT
                gp.stable_id AS profile_stable_id,
                arrayFilter(x -> x != '', splitByChar(',', ifNull(gps.ordered_sample_list, ''))) AS sample_ids
            FROM genetic_profile_samples AS gps
            INNER JOIN genetic_profile AS gp ON gp.genetic_profile_id = gps.genetic_profile_id
            WHERE gp.stable_id = :molecularProfileStableId
        ) AS parsed
        ARRAY JOIN arrayEnumerate(parsed.sample_ids) AS idx, parsed.sample_ids AS sample_internal_id
        LEFT JOIN sample AS s ON s.internal_id = toInt64(sample_internal_id)
        WHERE parsed.profile_stable_id = :molecularProfileStableId
        ORDER BY idx ASC
        """;
    return jdbcClient
        .sql(sql)
        .param("molecularProfileStableId", molecularProfileStableId)
        .query(STRING_ROW_MAPPER)
        .list();
  }

  @Override
  public CloseableIterator<GeneticProfileData> getData(String molecularProfileStableId) {
    String sql =
        """
        SELECT
            ga.values,
            ga.genetic_entity_id,
            ge.stable_id,
            ge.entity_type,
            g.entrez_gene_id,
            g.hugo_gene_symbol,
            g.type
        FROM genetic_alteration AS ga
        INNER JOIN genetic_profile AS gp ON gp.genetic_profile_id = ga.genetic_profile_id
        INNER JOIN genetic_entity AS ge ON ge.id = ga.genetic_entity_id
        LEFT JOIN gene AS g ON g.genetic_entity_id = ga.genetic_entity_id
        WHERE gp.stable_id = :molecularProfileStableId
        ORDER BY ga.genetic_entity_id ASC
        """;
    Stream<GeneticProfileData> stream =
        jdbcClient
            .sql(sql)
            .param("molecularProfileStableId", molecularProfileStableId)
            .query(PROFILE_DATA_ROW_MAPPER)
            .stream();
    return new StreamCloseableIterator<>(stream);
  }

  @Override
  public List<String> getDistinctGenericEntityMetaPropertyNames(String molecularProfileStableId) {
    String sql =
        """
        SELECT DISTINCT gep.name
        FROM genetic_profile AS gp
        INNER JOIN genetic_alteration AS ga ON ga.genetic_profile_id = gp.genetic_profile_id
        INNER JOIN generic_entity_properties AS gep ON gep.genetic_entity_id = ga.genetic_entity_id
        WHERE gp.stable_id = :molecularProfileStableId
        ORDER BY gep.name ASC
        """;
    return jdbcClient
        .sql(sql)
        .param("molecularProfileStableId", molecularProfileStableId)
        .query(STRING_ROW_MAPPER)
        .list();
  }

  @Override
  public CloseableIterator<GenericEntityProperty> getGenericEntityMetaProperties(
      String molecularProfileStableId) {
    String sql =
        """
        SELECT
            gep.genetic_entity_id,
            gep.name,
            gep.value
        FROM generic_entity_properties AS gep
        INNER JOIN genetic_alteration AS ga ON ga.genetic_entity_id = gep.genetic_entity_id
        INNER JOIN genetic_profile AS gp ON gp.genetic_profile_id = ga.genetic_profile_id
        WHERE gp.stable_id = :molecularProfileStableId
        ORDER BY gep.genetic_entity_id ASC
        """;
    Stream<GenericEntityProperty> stream =
        jdbcClient
            .sql(sql)
            .param("molecularProfileStableId", molecularProfileStableId)
            .query(ENTITY_PROPERTY_ROW_MAPPER)
            .stream();
    return new StreamCloseableIterator<>(stream);
  }
}
