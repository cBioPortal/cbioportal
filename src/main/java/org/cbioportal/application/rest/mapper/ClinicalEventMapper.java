package org.cbioportal.application.rest.mapper;

import java.util.List;
import org.cbioportal.application.rest.response.ClinicalEventDTO;
import org.cbioportal.domain.clinical.ClinicalEvent;
import org.cbioportal.domain.common.StudyTokenUtils;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(imports = StudyTokenUtils.class)
public interface ClinicalEventMapper {
  ClinicalEventMapper INSTANCE = Mappers.getMapper(ClinicalEventMapper.class);

  @Mapping(target = "startNumberOfDaysSinceDiagnosis", source = "startDate")
  @Mapping(target = "endNumberOfDaysSinceDiagnosis", source = "stopDate")
  @Mapping(
      target = "uniquePatientKey",
      expression =
          "java(event.patientId() == null || event.studyId() == null ? null : StudyTokenUtils.calculateBase64(event.patientId(), event.studyId()))")
  ClinicalEventDTO toDto(ClinicalEvent event);

  List<ClinicalEventDTO> toDtos(List<ClinicalEvent> events);
}
