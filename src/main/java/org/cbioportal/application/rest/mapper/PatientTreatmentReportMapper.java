package org.cbioportal.application.rest.mapper;

import org.cbioportal.application.rest.response.PatientTreatmentReportDTO;
import org.cbioportal.domain.treatment.PatientTreatmentReport;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper
public interface PatientTreatmentReportMapper {
  PatientTreatmentReportMapper INSTANCE = Mappers.getMapper(PatientTreatmentReportMapper.class);

  @Mapping(target = "totalPatients", source = "totalPatientCount")
  @Mapping(target = "totalSamples", source = "totalMutationCount")
  PatientTreatmentReportDTO toDTO(PatientTreatmentReport patientTreatmentReport);
}
