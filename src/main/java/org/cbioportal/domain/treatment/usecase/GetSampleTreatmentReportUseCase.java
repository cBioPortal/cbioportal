package org.cbioportal.domain.treatment.usecase;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.cbioportal.domain.treatment.SampleTreatmentReport;
import org.cbioportal.domain.treatment.SampleTreatmentRow;
import org.cbioportal.domain.treatment.TemporalRelation;
import org.cbioportal.domain.treatment.repository.TreatmentRepository;
import org.springframework.stereotype.Service;

@Service
public class GetSampleTreatmentReportUseCase {

  private final TreatmentRepository treatmentRepository;

  public GetSampleTreatmentReportUseCase(TreatmentRepository treatmentRepository) {
    this.treatmentRepository = treatmentRepository;
  }

  public SampleTreatmentReport execute(
      StudyViewFilterContext studyViewFilterContext, ProjectionType projection) {
    List<SampleTreatmentRow> rows =
        treatmentRepository.getSampleTreatments(studyViewFilterContext, projection).stream()
            .flatMap(
                st ->
                    Stream.of(
                        new SampleTreatmentRow(
                            TemporalRelation.Pre,
                            st.treatment(),
                            st.preSampleCount(),
                            st.preSamples() == null ? Set.of() : Set.copyOf(st.preSamples())),
                        new SampleTreatmentRow(
                            TemporalRelation.Post,
                            st.treatment(),
                            st.postSampleCount(),
                            st.postSamples() == null ? Set.of() : Set.copyOf(st.postSamples()))))
            .filter(row -> row.count() > 0)
            .toList();
    int totalSampleTreatmentCount =
        treatmentRepository.getTotalSampleTreatmentCount(studyViewFilterContext);
    return new SampleTreatmentReport(totalSampleTreatmentCount, rows);
  }
}
