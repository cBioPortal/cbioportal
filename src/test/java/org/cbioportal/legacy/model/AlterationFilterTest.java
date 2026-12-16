package org.cbioportal.legacy.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.junit.Test;

public class AlterationFilterTest {

  private final ObjectMapper mapper = new ObjectMapper();

  private AlterationFilter roundTrip(AlterationFilter filter) throws Exception {
    return mapper.readValue(mapper.writeValueAsString(filter), AlterationFilter.class);
  }

  @Test
  public void tierSelectionSurvivesSerialization() throws Exception {
    AlterationFilter filter = new AlterationFilter();
    filter.setTiersBooleanMap(Map.of("Tier 1", true, "Tier 2", false));

    AlterationFilter restored = roundTrip(filter);

    assertEquals(Map.of("Tier 1", true, "Tier 2", false), restored.getTiersBooleanMap());
    assertFalse(restored.getSelectedTiers().hasAll());
    List<String> selected =
        StreamSupport.stream(restored.getSelectedTiers().spliterator(), false)
            .collect(Collectors.toList());
    assertEquals(List.of("Tier 1"), selected);
  }

  @Test
  public void nullTierSelectionSurvivesSerialization() throws Exception {
    AlterationFilter filter = new AlterationFilter();
    filter.setTiersBooleanMap(null);

    assertTrue(roundTrip(filter).getSelectedTiers().hasNone());
  }

  @Test
  public void geneFilterQueryTierSelectionSurvivesSerialization() throws Exception {
    // Study View gene filters arrive as GeneFilterQuery JSON, so they go through the same setter.
    GeneFilterQuery query =
        mapper.readValue(
            "{\"hugoGeneSymbol\":\"BRCA1\",\"tiersBooleanMap\":{\"Tier 1\":true,\"Tier 2\":false}}",
            GeneFilterQuery.class);

    GeneFilterQuery restored =
        mapper.readValue(mapper.writeValueAsString(query), GeneFilterQuery.class);

    assertEquals(Map.of("Tier 1", true, "Tier 2", false), restored.getTiersBooleanMap());
    assertFalse(restored.getSelectedTiers().hasAll());
  }

  @Test
  public void defaultFilterStillSelectsAllTiers() throws Exception {
    assertTrue(roundTrip(new AlterationFilter()).getSelectedTiers().hasAll());
  }
}
