package org.cbioportal.application.rest.mapper;

import java.util.List;
import org.cbioportal.application.rest.response.PatientDTO;
import org.cbioportal.domain.cohort.Patient;
import org.cbioportal.domain.common.StudyTokenUtils;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(uses = CancerStudyMapper.class, imports = StudyTokenUtils.class)
public interface PatientMapper {
  PatientMapper INSTANCE = Mappers.getMapper(PatientMapper.class);

  @Mapping(target = "cancerStudy", source = "cancerStudy")
  @Mapping(target = "study", source = "cancerStudy")
  @Mapping(
      target = "uniquePatientKey",
      expression =
          "java(patient.uniquePatientKey() != null ? patient.uniquePatientKey() : StudyTokenUtils.calculateBase64(patient.patientId(), patient.studyId()))")
  @Mapping(target = "uniqueSampleKey", ignore = true)
  PatientDTO toDto(Patient patient);

  List<PatientDTO> toDtos(List<Patient> patients);
}
