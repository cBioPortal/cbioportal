package org.cbioportal.domain.treatment.usecase;

import java.util.List;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.cbioportal.domain.treatment.PatientTreatment;
import org.cbioportal.domain.treatment.PatientTreatmentReport;
import org.cbioportal.domain.treatment.repository.TreatmentRepository;
import org.springframework.stereotype.Service;

@Service
public class GetPatientTreatmentReportUseCase {

  private final TreatmentRepository treatmentRepository;

  public GetPatientTreatmentReportUseCase(TreatmentRepository treatmentRepository) {
    this.treatmentRepository = treatmentRepository;
  }

  public PatientTreatmentReport execute(StudyViewFilterContext studyViewFilterContext) {
    List<PatientTreatment> patientTreatments =
        treatmentRepository.getPatientTreatments(studyViewFilterContext);
    int totalPatientTreatmentCount =
        treatmentRepository.getTotalPatientTreatmentCount(studyViewFilterContext);
    return new PatientTreatmentReport(totalPatientTreatmentCount, 0, patientTreatments);
  }
}
