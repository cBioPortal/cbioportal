package org.cbioportal.domain.treatment;

import java.io.Serializable;
import java.util.List;

public record PatientTreatmentReport(
    int totalPatientCount,
    int totalMutationCount,
    List<PatientTreatment> patientTreatments)
    implements Serializable {}