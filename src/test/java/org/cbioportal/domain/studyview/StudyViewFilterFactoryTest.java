package org.cbioportal.domain.studyview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.cbioportal.legacy.model.MolecularProfile;
import org.cbioportal.legacy.persistence.enums.DataSource;
import org.cbioportal.legacy.web.columnar.util.CustomDataFilterUtil;
import org.cbioportal.legacy.web.parameter.ClinicalDataFilter;
import org.cbioportal.legacy.web.parameter.DataFilterValue;
import org.cbioportal.legacy.web.parameter.GenericAssayDataFilter;
import org.cbioportal.legacy.web.parameter.StudyViewFilter;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

@RunWith(MockitoJUnitRunner.class)
public class StudyViewFilterFactoryTest {

  private static final String STUDY_ID = "study_tcga_pub";
  private static final String PROFILE_TYPE = "generic_assay_profile";

  @Mock private CustomDataFilterUtil customDataFilterUtil;

  // Regression test: a genericAssayDataFilter without values (null or empty) should not cause
  // a downstream SQL error (analogous to the genomicDataFilter fix for #11206).
  @Test
  public void makeFiltersOutGenericAssayDataFilterWithNullValues() {
    StudyViewFilter studyViewFilter = new StudyViewFilter();
    studyViewFilter.setStudyIds(List.of(STUDY_ID));

    GenericAssayDataFilter filterWithNullValues =
        new GenericAssayDataFilter("stable_id", PROFILE_TYPE);
    GenericAssayDataFilter filterWithEmptyValues =
        new GenericAssayDataFilter("stable_id", PROFILE_TYPE);
    filterWithEmptyValues.setValues(List.of());
    studyViewFilter.setGenericAssayDataFilters(
        List.of(filterWithNullValues, filterWithEmptyValues));

    when(customDataFilterUtil.extractCustomDataSamples(studyViewFilter)).thenReturn(List.of());
    when(customDataFilterUtil.extractInvolvedCancerStudies(studyViewFilter))
        .thenReturn(List.of(STUDY_ID));

    MolecularProfile categoricalProfile = new MolecularProfile();
    categoricalProfile.setStableId(STUDY_ID + "_" + PROFILE_TYPE);
    categoricalProfile.setCancerStudyIdentifier(STUDY_ID);
    categoricalProfile.setDatatype("CATEGORICAL");
    Map<DataSource, List<MolecularProfile>> genericAssayProfilesMap =
        Map.of(DataSource.SAMPLE, List.of(categoricalProfile));

    StudyViewFilterContext context =
        StudyViewFilterFactory.make(studyViewFilter, customDataFilterUtil, genericAssayProfilesMap);

    // the values-less filter is a no-op and must be dropped, otherwise the mapper's
    // <foreach collection="genericAssayDataFilter.values"> throws on the null list
    assertTrue(context.genericAssayDataFilters().isEmpty());
    assertTrue(
        context
            .categorizedGenericAssayDataCountFilter()
            .getSampleCategoricalGenericAssayDataFilters()
            .isEmpty());
  }

  @Test
  public void makeKeepsGenericAssayDataFilterWithValues() {
    StudyViewFilter studyViewFilter = new StudyViewFilter();
    studyViewFilter.setStudyIds(List.of(STUDY_ID));

    GenericAssayDataFilter filterWithValues = new GenericAssayDataFilter("stable_id", PROFILE_TYPE);
    DataFilterValue dataFilterValue = new DataFilterValue();
    dataFilterValue.setValue("Gain");
    filterWithValues.setValues(List.of(dataFilterValue));
    studyViewFilter.setGenericAssayDataFilters(List.of(filterWithValues));

    when(customDataFilterUtil.extractCustomDataSamples(studyViewFilter)).thenReturn(List.of());
    when(customDataFilterUtil.extractInvolvedCancerStudies(studyViewFilter))
        .thenReturn(List.of(STUDY_ID));

    MolecularProfile categoricalProfile = new MolecularProfile();
    categoricalProfile.setStableId(STUDY_ID + "_" + PROFILE_TYPE);
    categoricalProfile.setCancerStudyIdentifier(STUDY_ID);
    categoricalProfile.setDatatype("CATEGORICAL");
    Map<DataSource, List<MolecularProfile>> genericAssayProfilesMap =
        Map.of(DataSource.SAMPLE, List.of(categoricalProfile));

    StudyViewFilterContext context =
        StudyViewFilterFactory.make(studyViewFilter, customDataFilterUtil, genericAssayProfilesMap);

    assertEquals(1, context.genericAssayDataFilters().size());
    assertEquals(
        1,
        context
            .categorizedGenericAssayDataCountFilter()
            .getSampleCategoricalGenericAssayDataFilters()
            .size());
  }

  // Regression test for the empty-list half of the null-or-empty predicate: a filter whose
  // values were explicitly set to an empty list must be dropped exactly like a null-valued one.
  @Test
  public void makeFiltersOutGenericAssayDataFilterWithEmptyValues() {
    StudyViewFilter studyViewFilter = new StudyViewFilter();
    studyViewFilter.setStudyIds(List.of(STUDY_ID));

    GenericAssayDataFilter filterWithEmptyValues =
        new GenericAssayDataFilter("stable_id", PROFILE_TYPE);
    filterWithEmptyValues.setValues(List.of());
    studyViewFilter.setGenericAssayDataFilters(List.of(filterWithEmptyValues));
    stubCustomDataFilterUtil(studyViewFilter);

    StudyViewFilterContext context =
        StudyViewFilterFactory.make(
            studyViewFilter, customDataFilterUtil, categoricalGenericAssayProfilesMap());

    assertTrue(context.genericAssayDataFilters().isEmpty());
    assertTrue(
        context
            .categorizedGenericAssayDataCountFilter()
            .getSampleCategoricalGenericAssayDataFilters()
            .isEmpty());
  }

  // A request mixing a valid filter with null/empty-valued ones should keep only the valid one,
  // rather than dropping the whole list or letting the invalid entries through.
  @Test
  public void makeKeepsOnlyValidGenericAssayDataFilterWhenMixedWithInvalidOnes() {
    StudyViewFilter studyViewFilter = new StudyViewFilter();
    studyViewFilter.setStudyIds(List.of(STUDY_ID));

    GenericAssayDataFilter filterWithNullValues =
        new GenericAssayDataFilter("null_values_id", PROFILE_TYPE);
    GenericAssayDataFilter filterWithEmptyValues =
        new GenericAssayDataFilter("empty_values_id", PROFILE_TYPE);
    filterWithEmptyValues.setValues(List.of());
    GenericAssayDataFilter filterWithValues = new GenericAssayDataFilter("valid_id", PROFILE_TYPE);
    DataFilterValue dataFilterValue = new DataFilterValue();
    dataFilterValue.setValue("Gain");
    filterWithValues.setValues(List.of(dataFilterValue));
    studyViewFilter.setGenericAssayDataFilters(
        List.of(filterWithNullValues, filterWithEmptyValues, filterWithValues));
    stubCustomDataFilterUtil(studyViewFilter);

    StudyViewFilterContext context =
        StudyViewFilterFactory.make(
            studyViewFilter, customDataFilterUtil, categoricalGenericAssayProfilesMap());

    assertEquals(1, context.genericAssayDataFilters().size());
    assertEquals("valid_id", context.genericAssayDataFilters().getFirst().getStableId());
    assertEquals(
        1,
        context
            .categorizedGenericAssayDataCountFilter()
            .getSampleCategoricalGenericAssayDataFilters()
            .size());
  }

  // Regression test for the 4-argument overload used directly by mapper tests (e.g.
  // ClickhouseSampleMapperTest#getFilteredSamplesWithGenomicDataFilterWithNoValues): it must
  // apply the same null-or-empty drop rule at context construction, not just the overload above
  // that also builds the categorized filter.
  @Test
  public void makeWithContextArgsFiltersOutGenericAssayDataFilterWithNullOrEmptyValues() {
    StudyViewFilter studyViewFilter = new StudyViewFilter();
    studyViewFilter.setStudyIds(List.of(STUDY_ID));

    GenericAssayDataFilter filterWithNullValues =
        new GenericAssayDataFilter("null_values_id", PROFILE_TYPE);
    GenericAssayDataFilter filterWithEmptyValues =
        new GenericAssayDataFilter("empty_values_id", PROFILE_TYPE);
    filterWithEmptyValues.setValues(List.of());
    studyViewFilter.setGenericAssayDataFilters(
        List.of(filterWithNullValues, filterWithEmptyValues));

    StudyViewFilterContext context =
        StudyViewFilterFactory.make(
            studyViewFilter, List.of(), studyViewFilter.getStudyIds(), null);

    assertTrue(context.genericAssayDataFilters().isEmpty());
  }

  // Regression test: a clinicalDataFilter without values (null or empty) should not cause
  // a downstream SQL error (isCategoricalClinicalDataFilter's unguarded getValues().getFirst()).
  @Test
  public void makeFiltersOutClinicalDataFilterWithNullOrEmptyValues() {
    StudyViewFilter studyViewFilter = new StudyViewFilter();
    studyViewFilter.setStudyIds(List.of(STUDY_ID));

    ClinicalDataFilter filterWithNullValues = new ClinicalDataFilter();
    filterWithNullValues.setAttributeId("null_values_attr");
    ClinicalDataFilter filterWithEmptyValues = new ClinicalDataFilter();
    filterWithEmptyValues.setAttributeId("empty_values_attr");
    filterWithEmptyValues.setValues(List.of());
    studyViewFilter.setClinicalDataFilters(List.of(filterWithNullValues, filterWithEmptyValues));
    stubCustomDataFilterUtil(studyViewFilter);

    StudyViewFilterContext context =
        StudyViewFilterFactory.make(studyViewFilter, customDataFilterUtil, Map.of());

    assertTrue(context.clinicalDataFilters().isEmpty());
  }

  // A request mixing a valid clinical filter with null/empty-valued ones should keep only the
  // valid one, rather than dropping the whole list or letting the invalid entries through.
  @Test
  public void makeKeepsOnlyValidClinicalDataFilterWhenMixedWithInvalidOnes() {
    StudyViewFilter studyViewFilter = new StudyViewFilter();
    studyViewFilter.setStudyIds(List.of(STUDY_ID));

    ClinicalDataFilter filterWithNullValues = new ClinicalDataFilter();
    filterWithNullValues.setAttributeId("null_values_attr");
    ClinicalDataFilter filterWithEmptyValues = new ClinicalDataFilter();
    filterWithEmptyValues.setAttributeId("empty_values_attr");
    filterWithEmptyValues.setValues(List.of());
    ClinicalDataFilter filterWithValues = new ClinicalDataFilter();
    filterWithValues.setAttributeId("valid_attr");
    DataFilterValue dataFilterValue = new DataFilterValue();
    dataFilterValue.setValue("Female");
    filterWithValues.setValues(List.of(dataFilterValue));
    studyViewFilter.setClinicalDataFilters(
        List.of(filterWithNullValues, filterWithEmptyValues, filterWithValues));
    stubCustomDataFilterUtil(studyViewFilter);

    StudyViewFilterContext context =
        StudyViewFilterFactory.make(studyViewFilter, customDataFilterUtil, Map.of());

    assertEquals(1, context.clinicalDataFilters().size());
    assertEquals("valid_attr", context.clinicalDataFilters().getFirst().getAttributeId());
  }

  // Regression test for the 4-argument overload used directly by mapper tests: it must apply
  // the same null-or-empty drop rule at context construction, not just the overload above that
  // also builds the categorized generic-assay filter.
  @Test
  public void makeWithContextArgsFiltersOutClinicalDataFilterWithNullOrEmptyValues() {
    StudyViewFilter studyViewFilter = new StudyViewFilter();
    studyViewFilter.setStudyIds(List.of(STUDY_ID));

    ClinicalDataFilter filterWithNullValues = new ClinicalDataFilter();
    filterWithNullValues.setAttributeId("null_values_attr");
    ClinicalDataFilter filterWithEmptyValues = new ClinicalDataFilter();
    filterWithEmptyValues.setAttributeId("empty_values_attr");
    filterWithEmptyValues.setValues(List.of());
    studyViewFilter.setClinicalDataFilters(List.of(filterWithNullValues, filterWithEmptyValues));

    StudyViewFilterContext context =
        StudyViewFilterFactory.make(
            studyViewFilter, List.of(), studyViewFilter.getStudyIds(), null);

    assertTrue(context.clinicalDataFilters().isEmpty());
  }

  // Regression test: merging the bins of one numerical filter must not add an empty
  // (null start, end and value) bin to a later filter that only selects 'NA'. The numerical
  // filter SQL reads that empty bin as "match every value", so the 'NA' selection was ignored.
  @Test
  public void makeDoesNotAddEmptyBinToNaOnlyGenericAssayDataFilter() {
    StudyViewFilter studyViewFilter = new StudyViewFilter();
    studyViewFilter.setStudyIds(List.of(STUDY_ID));

    GenericAssayDataFilter rangeFilter = new GenericAssayDataFilter("range_id", PROFILE_TYPE);
    rangeFilter.setValues(
        List.of(
            new DataFilterValue(new BigDecimal("1"), new BigDecimal("2")),
            new DataFilterValue(new BigDecimal("2"), new BigDecimal("3"))));
    GenericAssayDataFilter naFilter = new GenericAssayDataFilter("na_id", PROFILE_TYPE);
    naFilter.setValues(List.of(new DataFilterValue("NA")));
    studyViewFilter.setGenericAssayDataFilters(List.of(rangeFilter, naFilter));
    stubCustomDataFilterUtil(studyViewFilter);

    MolecularProfile limitValueProfile = new MolecularProfile();
    limitValueProfile.setStableId(STUDY_ID + "_" + PROFILE_TYPE);
    limitValueProfile.setCancerStudyIdentifier(STUDY_ID);
    limitValueProfile.setDatatype("LIMIT-VALUE");

    StudyViewFilterContext context =
        StudyViewFilterFactory.make(
            studyViewFilter,
            customDataFilterUtil,
            Map.of(DataSource.SAMPLE, List.of(limitValueProfile)));

    List<DataFilterValue> rangeValues = context.genericAssayDataFilters().get(0).getValues();
    assertEquals(1, rangeValues.size());
    assertEquals(0, new BigDecimal("1").compareTo(rangeValues.getFirst().getStart()));
    assertEquals(0, new BigDecimal("3").compareTo(rangeValues.getFirst().getEnd()));

    List<DataFilterValue> naValues = context.genericAssayDataFilters().get(1).getValues();
    assertEquals(1, naValues.size());
    assertEquals("NA", naValues.getFirst().getValue());
  }

  private void stubCustomDataFilterUtil(StudyViewFilter studyViewFilter) {
    when(customDataFilterUtil.extractCustomDataSamples(studyViewFilter)).thenReturn(List.of());
    when(customDataFilterUtil.extractInvolvedCancerStudies(studyViewFilter))
        .thenReturn(List.of(STUDY_ID));
  }

  private static Map<DataSource, List<MolecularProfile>> categoricalGenericAssayProfilesMap() {
    MolecularProfile categoricalProfile = new MolecularProfile();
    categoricalProfile.setStableId(STUDY_ID + "_" + PROFILE_TYPE);
    categoricalProfile.setCancerStudyIdentifier(STUDY_ID);
    categoricalProfile.setDatatype("CATEGORICAL");
    return Map.of(DataSource.SAMPLE, List.of(categoricalProfile));
  }
}
