package org.cbioportal.application.rest.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.cbioportal.domain.cohort.SampleIdentifier;
import org.cbioportal.domain.studyview.AlterationFilter;
import org.cbioportal.domain.studyview.AndedPatientTreatmentFilters;
import org.cbioportal.domain.studyview.AndedSampleTreatmentFilters;
import org.cbioportal.domain.studyview.ClinicalDataFilter;
import org.cbioportal.domain.studyview.DataFilter;
import org.cbioportal.domain.studyview.GeneFilter;
import org.cbioportal.domain.studyview.GenericAssayDataFilter;
import org.cbioportal.domain.studyview.GenericAssaySelectionFilter;
import org.cbioportal.domain.studyview.GenomicDataFilter;
import org.cbioportal.domain.studyview.MutationDataFilter;
import org.cbioportal.domain.studyview.NamespaceDataFilter;
import org.cbioportal.domain.studyview.StudyViewFilter;
import org.cbioportal.domain.studyview.StudyViewStructuralVariantFilter;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(Include.NON_NULL)
public record StudyViewFilterDTO(
    @Size(min = 1) List<SampleIdentifier> sampleIdentifiers,
    @Size(min = 1) List<String> studyIds,
    List<ClinicalDataFilter> clinicalDataFilters,
    @JsonDeserialize(contentUsing = GeneFilterDeserializer.class) List<GeneFilter> geneFilters,
    @Valid List<StudyViewStructuralVariantFilter> structuralVariantFilters,
    AndedSampleTreatmentFilters sampleTreatmentFilters,
    AndedSampleTreatmentFilters sampleTreatmentGroupFilters,
    AndedSampleTreatmentFilters sampleTreatmentTargetFilters,
    AndedPatientTreatmentFilters patientTreatmentFilters,
    AndedPatientTreatmentFilters patientTreatmentGroupFilters,
    AndedPatientTreatmentFilters patientTreatmentTargetFilters,
    List<List<String>> genomicProfiles,
    List<GenomicDataFilter> genomicDataFilters,
    List<GenericAssayDataFilter> genericAssayDataFilters,
    List<GenericAssaySelectionFilter> genericAssaySelectionFilters,
    List<List<String>> caseLists,
    List<ClinicalDataFilter> customDataFilters,
    AlterationFilter alterationFilter,
    List<DataFilter> clinicalEventFilters,
    List<MutationDataFilter> mutationDataFilters,
    List<NamespaceDataFilter> namespaceDataFilters) {

  public StudyViewFilter toDomain() {
    return new StudyViewFilter(
        sampleIdentifiers,
        studyIds,
        clinicalDataFilters,
        geneFilters,
        structuralVariantFilters != null ? structuralVariantFilters : List.of(),
        sampleTreatmentFilters,
        sampleTreatmentGroupFilters,
        sampleTreatmentTargetFilters,
        patientTreatmentFilters,
        patientTreatmentGroupFilters,
        patientTreatmentTargetFilters,
        genomicProfiles,
        genomicDataFilters,
        genericAssayDataFilters,
        genericAssaySelectionFilters,
        caseLists,
        customDataFilters,
        alterationFilter != null ? alterationFilter : AlterationFilter.DEFAULT_ALL,
        clinicalEventFilters,
        mutationDataFilters,
        namespaceDataFilters);
  }
}
