package org.cbioportal.domain.cohort.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.cbioportal.domain.cohort.Sample;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.studyview.StudyViewFilterContext;

public interface SampleRepository {

  List<Sample> getFilteredSamples(StudyViewFilterContext studyViewFilterContext);

  Stream<Sample> streamFilteredSamples(StudyViewFilterContext studyViewFilterContext);

  int getFilteredSamplesCount(StudyViewFilterContext studyViewFilterContext);

  List<Sample> fetchSamples(
      List<String> studyIds, List<String> sampleIds, ProjectionType projection);

  List<Sample> fetchSamplesBySampleListIds(
      Collection<String> sampleListIds, ProjectionType projection);

  CountMeta fetchMetaSamples(List<String> studyIds, List<String> sampleIds);

  CountMeta fetchMetaSamplesBySampleListIds(Collection<String> sampleListIds);

  List<Sample> getAllSamplesInStudy(
      String studyId,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction);

  CountMeta getMetaSamplesInStudy(String studyId);

  Optional<Sample> getSampleInStudy(String studyId, String sampleId);

  List<Sample> getAllSamplesOfPatientInStudy(
      String studyId,
      String patientId,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction);

  CountMeta getMetaSamplesOfPatientInStudy(String studyId, String patientId);

  List<Sample> getAllSamples(
      String keyword,
      Collection<String> studyIds,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sort,
      String direction);

  CountMeta getMetaSamples(String keyword, Collection<String> studyIds);
}
