package org.cbioportal.application.file.export;

import java.io.IOException;
import java.io.Writer;
import java.util.List;
import java.util.Optional;
import org.cbioportal.application.file.export.exporters.CancerStudyMetadataExporter;
import org.cbioportal.application.file.export.exporters.CancerTypeDataTypeExporter;
import org.cbioportal.application.file.export.exporters.CaseListsExporter;
import org.cbioportal.application.file.export.exporters.ClinicalPatientAttributesDataTypeExporter;
import org.cbioportal.application.file.export.exporters.ClinicalSampleAttributesDataTypeExporter;
import org.cbioportal.application.file.export.exporters.ClinicalTimelineDataTypeExporter;
import org.cbioportal.application.file.export.exporters.CnaContinuousDatatypeExporter;
import org.cbioportal.application.file.export.exporters.CnaDiscreteDatatypeExporter;
import org.cbioportal.application.file.export.exporters.CnaLog2ValueDatatypeExporter;
import org.cbioportal.application.file.export.exporters.CnaSegDatatypeExporter;
import org.cbioportal.application.file.export.exporters.Exporter;
import org.cbioportal.application.file.export.exporters.GenePanelMatrixDatatypeExporter;
import org.cbioportal.application.file.export.exporters.GenericAssayBinaryDatatypeExporter;
import org.cbioportal.application.file.export.exporters.GenericAssayCategoricalDatatypeExporter;
import org.cbioportal.application.file.export.exporters.GenericAssayLimitValueDatatypeExporter;
import org.cbioportal.application.file.export.exporters.MethylationContinuousDatatypeExporter;
import org.cbioportal.application.file.export.exporters.MrnaExpressionContinuousDatatypeExporter;
import org.cbioportal.application.file.export.exporters.MrnaExpressionDiscreteDatatypeExporter;
import org.cbioportal.application.file.export.exporters.MrnaExpressionZScoreDatatypeExporter;
import org.cbioportal.application.file.export.exporters.MutationExtendedDatatypeExporter;
import org.cbioportal.application.file.export.exporters.MutationUncalledDatatypeExporter;
import org.cbioportal.application.file.export.exporters.ProteinLevelContinuousDatatypeExporter;
import org.cbioportal.application.file.export.exporters.ProteinLevelLog2ValueDatatypeExporter;
import org.cbioportal.application.file.export.exporters.ProteinLevelZScoreDatatypeExporter;
import org.cbioportal.application.file.export.exporters.StructuralVariantDataTypeExporter;
import org.cbioportal.application.file.export.repositories.CancerStudyMetadataRepository;
import org.cbioportal.application.file.export.repositories.CaseListMetadataRepository;
import org.cbioportal.application.file.export.repositories.ClinicalAttributeDataRepository;
import org.cbioportal.application.file.export.repositories.CnaSegmentRepository;
import org.cbioportal.application.file.export.repositories.GenePanelMatrixRepository;
import org.cbioportal.application.file.export.repositories.GeneticProfileDataRepository;
import org.cbioportal.application.file.export.repositories.GeneticProfileRepository;
import org.cbioportal.application.file.export.repositories.JdbcCancerStudyMetadataExportRepository;
import org.cbioportal.application.file.export.repositories.JdbcCaseListMetadataExportRepository;
import org.cbioportal.application.file.export.repositories.JdbcClinicalAttributeDataExportRepository;
import org.cbioportal.application.file.export.repositories.JdbcCnaSegmentExportRepository;
import org.cbioportal.application.file.export.repositories.JdbcGenePanelMatrixExportRepository;
import org.cbioportal.application.file.export.repositories.JdbcGeneticProfileDataExportRepository;
import org.cbioportal.application.file.export.repositories.JdbcGeneticProfileExportRepository;
import org.cbioportal.application.file.export.repositories.JdbcMafRecordExportRepository;
import org.cbioportal.application.file.export.repositories.JdbcSVExportRepository;
import org.cbioportal.application.file.export.repositories.MafRecordRepository;
import org.cbioportal.application.file.export.repositories.SVRepository;
import org.cbioportal.application.file.export.services.CancerStudyMetadataService;
import org.cbioportal.application.file.export.services.CaseListMetadataService;
import org.cbioportal.application.file.export.services.ClinicalAttributeDataService;
import org.cbioportal.application.file.export.services.CnaSegmentService;
import org.cbioportal.application.file.export.services.ExportService;
import org.cbioportal.application.file.export.services.GenePanelMatrixService;
import org.cbioportal.application.file.export.services.GeneticProfileDataService;
import org.cbioportal.application.file.export.services.GeneticProfileService;
import org.cbioportal.application.file.export.services.MafRecordService;
import org.cbioportal.application.file.export.services.StructuralVariantService;
import org.cbioportal.application.security.CancerStudyPermissionEvaluator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.servlet.config.annotation.AsyncSupportConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@ConditionalOnProperty(name = "feature.study.export", havingValue = "true")
public class ExportConfig implements WebMvcConfigurer {

  @Value("${feature.study.export.timeout_ms:600000}")
  private long timeoutMs;

  @Override
  public void configureAsyncSupport(AsyncSupportConfigurer configurer) {
    configurer.setDefaultTimeout(timeoutMs);
  }

  @Bean
  public CancerStudyMetadataRepository cancerStudyMetadataRepository(JdbcClient jdbcClient) {
    return new JdbcCancerStudyMetadataExportRepository(jdbcClient);
  }

  @Bean
  public CancerStudyMetadataService cancerStudyMetadataService(
      CancerStudyMetadataRepository cancerStudyMetadataRepository) {
    return new CancerStudyMetadataService(cancerStudyMetadataRepository);
  }

  @Bean
  public ClinicalAttributeDataRepository clinicalAttributeDataRepository(JdbcClient jdbcClient) {
    return new JdbcClinicalAttributeDataExportRepository(jdbcClient);
  }

  @Bean
  public ClinicalAttributeDataService clinicalDataAttributeDataService(
      ClinicalAttributeDataRepository clinicalAttributeDataRepository) {
    return new ClinicalAttributeDataService(clinicalAttributeDataRepository);
  }

  @Bean
  public MafRecordRepository mafRecordRepository(JdbcClient jdbcClient) {
    return new JdbcMafRecordExportRepository(jdbcClient);
  }

  @Bean
  public MafRecordService mafRecordService(MafRecordRepository mafRecordRepository) {
    return new MafRecordService(mafRecordRepository);
  }

  @Bean
  public SVRepository structuralVariantRepository(JdbcClient jdbcClient) {
    return new JdbcSVExportRepository(jdbcClient);
  }

  @Bean
  public StructuralVariantService structuralVariantService(SVRepository svRepository) {
    return new StructuralVariantService(svRepository);
  }

  @Bean
  public CnaSegmentRepository cnaSegmentRepository(JdbcClient jdbcClient) {
    return new JdbcCnaSegmentExportRepository(jdbcClient);
  }

  @Bean
  public CnaSegmentService cnaSegmentService(CnaSegmentRepository cnaSegmentRepository) {
    return new CnaSegmentService(cnaSegmentRepository);
  }

  @Bean
  public GeneticProfileRepository geneticProfileRepository(JdbcClient jdbcClient) {
    return new JdbcGeneticProfileExportRepository(jdbcClient);
  }

  @Bean
  public GeneticProfileService geneticProfileService(
      GeneticProfileRepository geneticProfileRepository) {
    return new GeneticProfileService(geneticProfileRepository);
  }

  @Bean
  public GeneticProfileDataRepository geneticProfileDataRepository(JdbcClient jdbcClient) {
    return new JdbcGeneticProfileDataExportRepository(jdbcClient);
  }

  @Bean
  public GeneticProfileDataService geneticProfileDataService(
      GeneticProfileDataRepository geneticProfileDataRepository) {
    return new GeneticProfileDataService(geneticProfileDataRepository);
  }

  @Bean
  public GenePanelMatrixRepository genePanelMatrixRepository(JdbcClient jdbcClient) {
    return new JdbcGenePanelMatrixExportRepository(jdbcClient);
  }

  @Bean
  public GenePanelMatrixService genePanelMatrixService(
      GenePanelMatrixRepository genePanelMatrixRepository) {
    return new GenePanelMatrixService(genePanelMatrixRepository);
  }

  @Bean
  public CaseListMetadataRepository caseListMetadataRepository(JdbcClient jdbcClient) {
    return new JdbcCaseListMetadataExportRepository(jdbcClient);
  }

  @Bean
  public CaseListMetadataService caseListMetadataService(
      CaseListMetadataRepository caseListMetadataRepository) {
    return new CaseListMetadataService(caseListMetadataRepository);
  }

  @Bean
  @ConditionalOnBean(CancerStudyPermissionEvaluator.class)
  public ExportService exportService(
      CancerStudyMetadataService cancerStudyMetadataService,
      CancerStudyPermissionEvaluator cancerStudyPermissionEvaluator,
      List<Exporter> exporters) {
    return new ExportService(cancerStudyMetadataService, cancerStudyPermissionEvaluator, exporters);
  }

  @Bean
  @ConditionalOnMissingBean(CancerStudyPermissionEvaluator.class)
  public ExportService exportServiceWithoutAuth(
      CancerStudyMetadataService cancerStudyMetadataService, List<Exporter> exporters) {
    return new ExportService(cancerStudyMetadataService, null, exporters);
  }

  @Bean
  public List<Exporter> exporters(
      CancerStudyMetadataExporter cancerStudyMetadataExporter,
      CancerTypeDataTypeExporter cancerTypeDataTypeExporter,
      ClinicalPatientAttributesDataTypeExporter clinicalPatientAttributesMetadataAndDataExporter,
      ClinicalSampleAttributesDataTypeExporter clinicalSampleAttributesMetadataAndDataExporter,
      ClinicalTimelineDataTypeExporter clinicalTimelineDataTypeExporter,
      MutationExtendedDatatypeExporter mutationExtendedDatatypeExporter,
      MutationUncalledDatatypeExporter mutationUncalledDatatypeExporter,
      StructuralVariantDataTypeExporter structuralVariantDataTypeExporter,
      MrnaExpressionContinuousDatatypeExporter mrnaExpressionContinuousDatatypeExporter,
      MrnaExpressionZScoreDatatypeExporter mrnaExpressionZScoreDatatypeExporter,
      MrnaExpressionDiscreteDatatypeExporter mrnaExpressionDiscreteDatatypeExporter,
      CnaDiscreteDatatypeExporter cnaDiscreteDatatypeExporter,
      CnaContinuousDatatypeExporter cnaContinuousDatatypeExporter,
      CnaLog2ValueDatatypeExporter cnaLog2ValueDatatypeExporter,
      CnaSegDatatypeExporter cnaSegDatatypeExporter,
      ProteinLevelContinuousDatatypeExporter proteinLevelContinuousDatatypeExporter,
      ProteinLevelZScoreDatatypeExporter proteinLevelZScoreDatatypeExporter,
      ProteinLevelLog2ValueDatatypeExporter proteinLevelLog2ValueDatatypeExporter,
      GenericAssayLimitValueDatatypeExporter genericAssayLimitValueDatatypeExporter,
      GenericAssayCategoricalDatatypeExporter genericAssayCategoricalDatatypeExporter,
      GenericAssayBinaryDatatypeExporter genericAssayBinaryDatatypeExporter,
      MethylationContinuousDatatypeExporter methylationContinuousDatatypeExporter,
      GenePanelMatrixDatatypeExporter genePanelMatrixDatatypeExporter,
      CaseListsExporter caseListsExporter,
      Exporter readmeExporter) {
    return List.of(
        cancerStudyMetadataExporter,
        cancerTypeDataTypeExporter,
        clinicalPatientAttributesMetadataAndDataExporter,
        clinicalSampleAttributesMetadataAndDataExporter,
        clinicalTimelineDataTypeExporter,
        mutationExtendedDatatypeExporter,
        mutationUncalledDatatypeExporter,
        structuralVariantDataTypeExporter,
        mrnaExpressionContinuousDatatypeExporter,
        mrnaExpressionZScoreDatatypeExporter,
        mrnaExpressionDiscreteDatatypeExporter,
        cnaDiscreteDatatypeExporter,
        cnaContinuousDatatypeExporter,
        cnaLog2ValueDatatypeExporter,
        cnaSegDatatypeExporter,
        proteinLevelContinuousDatatypeExporter,
        proteinLevelZScoreDatatypeExporter,
        proteinLevelLog2ValueDatatypeExporter,
        genericAssayLimitValueDatatypeExporter,
        genericAssayCategoricalDatatypeExporter,
        genericAssayBinaryDatatypeExporter,
        methylationContinuousDatatypeExporter,
        genePanelMatrixDatatypeExporter,
        caseListsExporter,
        readmeExporter);
  }

  @Bean
  public CancerTypeDataTypeExporter cancerTypeDataTypeExporter(
      CancerStudyMetadataService cancerStudyMetadataService) {
    return new CancerTypeDataTypeExporter(cancerStudyMetadataService);
  }

  @Bean
  public CancerStudyMetadataExporter cancerStudyMetadataExporter(
      CancerStudyMetadataService cancerStudyMetadataService) {
    return new CancerStudyMetadataExporter(cancerStudyMetadataService);
  }

  @Bean
  public ClinicalPatientAttributesDataTypeExporter clinicalPatientAttributesMetadataAndDataExporter(
      ClinicalAttributeDataService clinicalDataAttributeDataService) {
    return new ClinicalPatientAttributesDataTypeExporter(clinicalDataAttributeDataService);
  }

  @Bean
  public ClinicalSampleAttributesDataTypeExporter clinicalSampleAttributesMetadataAndDataExporter(
      ClinicalAttributeDataService clinicalDataAttributeDataService) {
    return new ClinicalSampleAttributesDataTypeExporter(clinicalDataAttributeDataService);
  }

  @Bean
  public ClinicalTimelineDataTypeExporter clinicalTimelineDataTypeExporter(
      ClinicalAttributeDataService clinicalDataAttributeDataService) {
    return new ClinicalTimelineDataTypeExporter(clinicalDataAttributeDataService);
  }

  @Bean
  public MutationExtendedDatatypeExporter mutationExtendedDatatypeExporter(
      GeneticProfileService geneticProfileService, MafRecordService mafRecordService) {
    return new MutationExtendedDatatypeExporter(geneticProfileService, mafRecordService);
  }

  @Bean
  public MutationUncalledDatatypeExporter mutationUncalledDatatypeExporter(
      GeneticProfileService geneticProfileService, MafRecordService mafRecordService) {
    return new MutationUncalledDatatypeExporter(geneticProfileService, mafRecordService);
  }

  @Bean
  public StructuralVariantDataTypeExporter structuralVariantDataTypeExporter(
      GeneticProfileService geneticProfileService,
      StructuralVariantService structuralVariantService) {
    return new StructuralVariantDataTypeExporter(geneticProfileService, structuralVariantService);
  }

  @Bean
  public MrnaExpressionContinuousDatatypeExporter mrnaExpressionContinuousDatatypeExporter(
      GeneticProfileService geneticProfileService,
      GeneticProfileDataService geneticProfileDataService) {
    return new MrnaExpressionContinuousDatatypeExporter(
        geneticProfileService, geneticProfileDataService);
  }

  @Bean
  public MrnaExpressionZScoreDatatypeExporter mrnaExpressionZScoreDatatypeExporter(
      GeneticProfileService geneticProfileService,
      GeneticProfileDataService geneticProfileDataService) {
    return new MrnaExpressionZScoreDatatypeExporter(
        geneticProfileService, geneticProfileDataService);
  }

  @Bean
  public MrnaExpressionDiscreteDatatypeExporter mrnaExpressionDiscreteDatatypeExporter(
      GeneticProfileService geneticProfileService,
      GeneticProfileDataService geneticProfileDataService) {
    return new MrnaExpressionDiscreteDatatypeExporter(
        geneticProfileService, geneticProfileDataService);
  }

  @Bean
  public CnaDiscreteDatatypeExporter cnaDiscreteDatatypeExporter(
      GeneticProfileService geneticProfileService,
      GeneticProfileDataService geneticProfileDataService) {
    return new CnaDiscreteDatatypeExporter(geneticProfileService, geneticProfileDataService);
  }

  @Bean
  public CnaContinuousDatatypeExporter cnaContinuousDatatypeExporter(
      GeneticProfileService geneticProfileService,
      GeneticProfileDataService geneticProfileDataService) {
    return new CnaContinuousDatatypeExporter(geneticProfileService, geneticProfileDataService);
  }

  @Bean
  public CnaLog2ValueDatatypeExporter cnaLog2ValueDatatypeExporter(
      GeneticProfileService geneticProfileService,
      GeneticProfileDataService geneticProfileDataService) {
    return new CnaLog2ValueDatatypeExporter(geneticProfileService, geneticProfileDataService);
  }

  @Bean
  public CnaSegDatatypeExporter cnaSegDatatypeExporter(
      CancerStudyMetadataService cancerStudyMetadataService, CnaSegmentService cnaSegmentService) {
    return new CnaSegDatatypeExporter(cancerStudyMetadataService, cnaSegmentService);
  }

  @Bean
  public ProteinLevelContinuousDatatypeExporter proteinLevelContinuousDatatypeExporter(
      GeneticProfileService geneticProfileService,
      GeneticProfileDataService geneticProfileDataService) {
    return new ProteinLevelContinuousDatatypeExporter(
        geneticProfileService, geneticProfileDataService);
  }

  @Bean
  public ProteinLevelZScoreDatatypeExporter proteinLevelZScoreDatatypeExporter(
      GeneticProfileService geneticProfileService,
      GeneticProfileDataService geneticProfileDataService) {
    return new ProteinLevelZScoreDatatypeExporter(geneticProfileService, geneticProfileDataService);
  }

  @Bean
  public ProteinLevelLog2ValueDatatypeExporter proteinLevelLog2ValueDatatypeExporter(
      GeneticProfileService geneticProfileService,
      GeneticProfileDataService geneticProfileDataService) {
    return new ProteinLevelLog2ValueDatatypeExporter(
        geneticProfileService, geneticProfileDataService);
  }

  @Bean
  public GenericAssayLimitValueDatatypeExporter genericAssayLimitValueDatatypeExporter(
      GeneticProfileService geneticProfileService,
      GeneticProfileDataService geneticProfileDataService) {
    return new GenericAssayLimitValueDatatypeExporter(
        geneticProfileService, geneticProfileDataService);
  }

  @Bean
  public GenericAssayCategoricalDatatypeExporter genericAssayCategoricalDatatypeExporter(
      GeneticProfileService geneticProfileService,
      GeneticProfileDataService geneticProfileDataService) {
    return new GenericAssayCategoricalDatatypeExporter(
        geneticProfileService, geneticProfileDataService);
  }

  @Bean
  public GenericAssayBinaryDatatypeExporter genericAssayBinaryDatatypeExporter(
      GeneticProfileService geneticProfileService,
      GeneticProfileDataService geneticProfileDataService) {
    return new GenericAssayBinaryDatatypeExporter(geneticProfileService, geneticProfileDataService);
  }

  @Bean
  public MethylationContinuousDatatypeExporter methylationContinuousDatatypeExporter(
      GeneticProfileService geneticProfileService,
      GeneticProfileDataService geneticProfileDataService) {
    return new MethylationContinuousDatatypeExporter(
        geneticProfileService, geneticProfileDataService);
  }

  @Bean
  public GenePanelMatrixDatatypeExporter genePanelMatrixDatatypeExporter(
      GenePanelMatrixService genePanelMatrixService) {
    return new GenePanelMatrixDatatypeExporter(genePanelMatrixService);
  }

  @Bean
  public CaseListsExporter caseListsExporter(CaseListMetadataService caseListMetadataService) {
    return new CaseListsExporter(caseListMetadataService);
  }

  @Bean
  public Exporter readmeExporter() {
    return (fileWriterFactory, studyDetails) -> {
      try (Writer readmeWriter = fileWriterFactory.newWriter("README.txt")) {
        readmeWriter.write(
            "This is a README file for the study "
                + Optional.ofNullable(studyDetails.getExportWithStudyId())
                    .orElseGet(studyDetails::getStudyId)
                + ".\n");
        readmeWriter.write(
            """
                    This study export may not include all data types available in the study, as export is implemented only for certain data types.
                    Refer to the documentation for details on the data files included in this export.
                    """);
      } catch (IOException e) {
        throw new ExportException("Error writing README file", e);
      }
      return true;
    };
  }
}
