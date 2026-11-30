package org.cbioportal.domain.treatment.repository;

import java.util.List;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.cbioportal.domain.treatment.PatientTreatment;
import org.cbioportal.domain.treatment.SampleTreatment;

public interface TreatmentRepository {

  List<PatientTreatment> getPatientTreatments(StudyViewFilterContext studyViewFilterContext);

  int getTotalPatientTreatmentCount(StudyViewFilterContext studyViewFilterContext);

  List<SampleTreatment> getSampleTreatments(
      StudyViewFilterContext studyViewFilterContext, ProjectionType projection);

  int getTotalSampleTreatmentCount(StudyViewFilterContext studyViewFilterContext);
}
