package org.cbioportal.application.rest.vcolumnstore;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.cbioportal.application.rest.availability.UnavailableStudyIdentifiers;
import org.cbioportal.domain.clinical.ClinicalData;
import org.cbioportal.domain.clinical.ClinicalDataType;
import org.cbioportal.domain.clinical.repository.ClinicalDataRepository;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.genomic.cna.repository.CnaRepository;
import org.cbioportal.domain.genomic.mutation.usecase.MutationUseCases;
import org.cbioportal.domain.study.CancerStudyMetadata;
import org.cbioportal.domain.study.usecase.GetCancerStudyMetadataUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Standalone MockMvc JSON contract tests for critical vcolumnstore REST endpoints. Exercises Spring
 * MVC URL routing, query param binding, Jackson request/response serialization, and
 * StreamingResponseBody output.
 */
class ColumnStoreRestContractMockMvcTest {

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    DriverManagerDataSource ds =
        new DriverManagerDataSource(
            "jdbc:h2:mem:contract_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1;NON_KEYWORDS=KEY",
            "sa",
            "");
    JdbcClient jdbcClient = JdbcClient.create(ds);

    jdbcClient
        .sql(
            """
                                CREATE TABLE clinical_event_data_derived (
                                  cancer_study_identifier VARCHAR(64),
                                  event_type VARCHAR(64),
                                  key VARCHAR(64),
                                  `value` VARCHAR(64)
                                )
                                """)
        .update();
    jdbcClient
        .sql(
            "INSERT INTO clinical_event_data_derived VALUES ('lgg_ucsf_2014', 'TREATMENT', 'AGENT', 'TMZ')")
        .update();

    jdbcClient
        .sql(
            """
                                CREATE TABLE clinical_data_derived (
                                  cancer_study_identifier VARCHAR(64),
                                  attribute_name VARCHAR(64),
                                  attribute_value VARCHAR(64),
                                  type VARCHAR(32),
                                  sample_unique_id VARCHAR(64),
                                  patient_unique_id VARCHAR(64)
                                )
                                """)
        .update();
    jdbcClient
        .sql(
            "INSERT INTO clinical_data_derived VALUES ('lgg_ucsf_2014', 'AGE', '28', 'PATIENT', 'P01_Pri', 'P01')")
        .update();
    jdbcClient
        .sql(
            "INSERT INTO clinical_data_derived VALUES ('lgg_ucsf_2014', 'AGE', '42', 'PATIENT', 'P02_Pri', 'P02')")
        .update();

    ColumnStoreTreatmentController treatmentController =
        new ColumnStoreTreatmentController(jdbcClient);

    ClinicalDataRepository clinicalDataRepository = mock(ClinicalDataRepository.class);
    when(clinicalDataRepository.fetchClinicalDataSummary(
            null, null, List.of("lgg_ucsf_2014"), ClinicalDataType.SAMPLE))
        .thenReturn(
            List.of(
                ClinicalData.summary(
                    1, "P01_Pri", "P01", "lgg_ucsf_2014", "CANCER_TYPE", "Glioma")));
    when(clinicalDataRepository.fetchClinicalDataSummary(
            null, null, List.of("lgg_ucsf_2014"), ClinicalDataType.PATIENT))
        .thenReturn(List.of(ClinicalData.summary(2, null, "P01", "lgg_ucsf_2014", "AGE", "28")));
    ColumnStoreClinicalAttributeAndDataController clinicalTableController =
        new ColumnStoreClinicalAttributeAndDataController(jdbcClient, clinicalDataRepository);

    GetCancerStudyMetadataUseCase studyUseCase = mock(GetCancerStudyMetadataUseCase.class);
    CancerStudyMetadata studyMeta = mock(CancerStudyMetadata.class);
    when(studyMeta.cancerStudyIdentifier()).thenReturn("lgg_ucsf_2014");
    when(studyUseCase.execute(eq(ProjectionType.SUMMARY), any())).thenReturn(List.of(studyMeta));
    UnavailableStudyIdentifiers unavailable = mock(UnavailableStudyIdentifiers.class);
    when(unavailable.get()).thenReturn(Map.of());
    ColumnStoreStudyController studyController =
        new ColumnStoreStudyController(studyUseCase, null, unavailable, false);

    CnaRepository cnaRepository = mock(CnaRepository.class);
    ColumnStorePortalMetadataController portalMetadataController =
        new ColumnStorePortalMetadataController(
            jdbcClient, cnaRepository, "", "", "", "", "", "", "", "", "", "", false);

    MutationUseCases mutationUseCases = mock(MutationUseCases.class, RETURNS_DEEP_STUBS);
    when(mutationUseCases.fetchAllMutationsInProfileUseCase().stream(any(), any()))
        .thenReturn(Stream.empty());
    ColumnStoreMolecularProfileAndMutationController mpController =
        new ColumnStoreMolecularProfileAndMutationController(
            jdbcClient, mutationUseCases, cnaRepository, new ObjectMapper());

    mockMvc =
        MockMvcBuilders.standaloneSetup(
                treatmentController,
                clinicalTableController,
                studyController,
                portalMetadataController,
                mpController)
            .build();
  }

  @Test
  void displayTreatmentsAcceptsBareJsonArrayAndRejectsWrapperObject() throws Exception {
    mockMvc
        .perform(
            post("/api/treatments/display-patient")
                .contentType(MediaType.APPLICATION_JSON)
                .content("[\"lgg_ucsf_2014\"]"))
        .andExpect(status().isOk())
        .andExpect(content().string("true"));

    mockMvc
        .perform(
            post("/api/treatments/display-sample")
                .contentType(MediaType.APPLICATION_JSON)
                .content("[\"unknown_study\"]"))
        .andExpect(status().isOk())
        .andExpect(content().string("false"));

    // Frontend regression guard: wrapper object must fail deserialization with 400
    mockMvc
        .perform(
            post("/api/treatments/display-patient")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"studyIds\":[\"lgg_ucsf_2014\"]}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void fetchClinicalDataTableSerializesMergedByUniqueSampleKey() throws Exception {
    mockMvc
        .perform(
            post("/api/clinical-data-table/fetch")
                .param("pageSize", "500")
                .param("pageNumber", "0")
                .param("direction", "ASC")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"studyIds\":[\"lgg_ucsf_2014\"]}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.byUniqueSampleKey").isMap())
        .andExpect(
            jsonPath("$.byUniqueSampleKey.*.length()").value(org.hamcrest.Matchers.contains(2)));
  }

  @Test
  void fetchStudiesAcceptsBareJsonArrayAndSerializesStudyId() throws Exception {
    mockMvc
        .perform(
            post("/api/studies/fetch")
                .param("projection", "SUMMARY")
                .contentType(MediaType.APPLICATION_JSON)
                .content("[\"lgg_ucsf_2014\"]"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].studyId").value("lgg_ucsf_2014"));
  }

  @Test
  void fetchClinicalAttributeCountsSerializesExpectedFields() throws Exception {
    mockMvc
        .perform(
            post("/api/clinical-attributes/counts/fetch")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"studyIds\":[\"lgg_ucsf_2014\"]}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray())
        .andExpect(jsonPath("$[0].clinicalAttributeId").value("AGE"))
        .andExpect(jsonPath("$[0].count").value(2));
  }

  @Test
  void fetchMutationsInProfileStreamsJsonArray() throws Exception {
    MvcResult mvcResult =
        mockMvc
            .perform(
                post("/api/molecular-profiles/lgg_ucsf_2014_mutations/mutations/fetch")
                    .param("projection", "SUMMARY")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"sampleIds\":[\"P01_Pri\"]}"))
            .andExpect(request().asyncStarted())
            .andReturn();

    mockMvc
        .perform(asyncDispatch(mvcResult))
        .andExpect(status().isOk())
        .andExpect(content().json("[]"));
  }
}
