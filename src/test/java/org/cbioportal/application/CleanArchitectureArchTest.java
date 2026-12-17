package org.cbioportal.application;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Set;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RestController;

/**
 * Architecture test enforcing Clean Architecture layer boundaries and preventing legacy code
 * sprawl, in accordance with AGENTS.md ("New features should use the new persistence stack
 * (domain/infrastructure layers), not the legacy service layer").
 *
 * <p>Existing legacy coupling in {@code domain} and {@code application.rest} is explicitly
 * allowlisted as {@code TODO}s so it can be burned down incrementally without allowing new
 * regressions.
 */
@AnalyzeClasses(packages = "org.cbioportal", importOptions = ImportOption.DoNotIncludeTests.class)
public class CleanArchitectureArchTest {

  /**
   * Domain classes that currently reference {@code infrastructure} types and should be decoupled
   * into domain value objects.
   */
  private static final Set<String> DOMAIN_TO_INFRASTRUCTURE_ALLOWLIST =
      Set.of(
          "org.cbioportal.domain.coexpression.repository.CoExpressionRepository",
          "org.cbioportal.domain.coexpression.usecase.FetchCoExpressionsUseCase");

  /**
   * Domain classes that currently depend on legacy services or repositories and should be migrated
   * to domain repositories/use cases.
   */
  private static final Set<String> DOMAIN_TO_LEGACY_SERVICE_ALLOWLIST =
      Set.of(
          "org.cbioportal.domain.alteration.usecase.GetAlterationCountByGeneUseCase",
          "org.cbioportal.domain.alteration.usecase.GetCnaAlterationCountByGeneUseCase",
          "org.cbioportal.domain.coexpression.usecase.FetchCoExpressionsUseCase",
          "org.cbioportal.domain.sample.usecase.GetAllSamplesInStudyUseCase",
          "org.cbioportal.domain.sample.usecase.GetAllSamplesOfPatientInStudyUseCase",
          "org.cbioportal.domain.sample.usecase.GetMetaSamplesInStudyUseCase",
          "org.cbioportal.domain.sample.usecase.GetMetaSamplesOfPatientInStudyUseCase",
          "org.cbioportal.domain.sample.usecase.GetSampleInStudyUseCase");

  /**
   * Application REST classes that still reference legacy services or mappers during the transition.
   */
  private static final Set<String> APPLICATION_REST_TO_LEGACY_SERVICE_ALLOWLIST =
      Set.of(
          "org.cbioportal.application.rest.availability.UnavailableStudyIdentifiers",
          "org.cbioportal.application.rest.vcolumnstore.ColumnStoreSampleController",
          "org.cbioportal.application.rest.vcolumnstore.ColumnarStoreStudyViewController");

  /**
   * Existing controllers in {@code org.cbioportal.legacy.web}. No new controllers may be added
   * here; new endpoints belong in {@code org.cbioportal.application.rest}.
   */
  private static final Set<String> LEGACY_WEB_CONTROLLERS =
      Set.of(
          "org.cbioportal.legacy.web.AlterationDriverAnnotationController",
          "org.cbioportal.legacy.web.CacheController",
          "org.cbioportal.legacy.web.CacheStatsController",
          "org.cbioportal.legacy.web.CancerTypeController",
          "org.cbioportal.legacy.web.ClinicalAttributeController",
          "org.cbioportal.legacy.web.ClinicalAttributeCountController",
          "org.cbioportal.legacy.web.ClinicalDataController",
          "org.cbioportal.legacy.web.ClinicalDataEnrichmentController",
          "org.cbioportal.legacy.web.ClinicalEventController",
          "org.cbioportal.legacy.web.CopyNumberSegmentController",
          "org.cbioportal.legacy.web.DataAccessTokenController",
          "org.cbioportal.legacy.web.DiscreteCopyNumberController",
          "org.cbioportal.legacy.web.DiscreteCopyNumberCountController",
          "org.cbioportal.legacy.web.DocRedirectController",
          "org.cbioportal.legacy.web.ExpressionEnrichmentController",
          "org.cbioportal.legacy.web.GeneController",
          "org.cbioportal.legacy.web.GenePanelController",
          "org.cbioportal.legacy.web.GenePanelDataController",
          "org.cbioportal.legacy.web.GenericAssayController",
          "org.cbioportal.legacy.web.GenericAssayDataController",
          "org.cbioportal.legacy.web.GenericAssayEnrichmentController",
          "org.cbioportal.legacy.web.GenesetController",
          "org.cbioportal.legacy.web.GenesetCorrelationController",
          "org.cbioportal.legacy.web.GenesetDataController",
          "org.cbioportal.legacy.web.GenesetHierarchyController",
          "org.cbioportal.legacy.web.IndexPageController",
          "org.cbioportal.legacy.web.InfoController",
          "org.cbioportal.legacy.web.LegacyApiController",
          "org.cbioportal.legacy.web.LoginPageController",
          "org.cbioportal.legacy.web.MatchMinerController",
          "org.cbioportal.legacy.web.MolecularDataController",
          "org.cbioportal.legacy.web.MolecularProfileController",
          "org.cbioportal.legacy.web.MrnaPercentileController",
          "org.cbioportal.legacy.web.MskEntityTranslationController",
          "org.cbioportal.legacy.web.MutationController",
          "org.cbioportal.legacy.web.MutationCountController",
          "org.cbioportal.legacy.web.MutationSpectrumController",
          "org.cbioportal.legacy.web.NamespaceAttributeController",
          "org.cbioportal.legacy.web.NamespaceAttributeCountController",
          "org.cbioportal.legacy.web.NamespaceDataController",
          "org.cbioportal.legacy.web.OAuth2DataAccessTokenController",
          "org.cbioportal.legacy.web.PatientController",
          "org.cbioportal.legacy.web.PublicVirtualStudiesController",
          "org.cbioportal.legacy.web.ReferenceGenomeGeneController",
          "org.cbioportal.legacy.web.ResourceDataController",
          "org.cbioportal.legacy.web.ResourceDefinitionController",
          "org.cbioportal.legacy.web.SamlAndBasicLoginController",
          "org.cbioportal.legacy.web.SampleController",
          "org.cbioportal.legacy.web.SampleListController",
          "org.cbioportal.legacy.web.ServerStatusController",
          "org.cbioportal.legacy.web.SessionServiceController",
          "org.cbioportal.legacy.web.SignificantCopyNumberRegionController",
          "org.cbioportal.legacy.web.SignificantlyMutatedGenesController",
          "org.cbioportal.legacy.web.StaticDataTimestampController",
          "org.cbioportal.legacy.web.StructuralVariantController",
          "org.cbioportal.legacy.web.StudyController",
          "org.cbioportal.legacy.web.StudyViewController",
          "org.cbioportal.legacy.web.SurvivalController",
          "org.cbioportal.legacy.web.TestController",
          "org.cbioportal.legacy.web.TreatmentController",
          "org.cbioportal.legacy.web.VariantCountController",
          "org.cbioportal.legacy.web.studyview.CustomDataController");

  @ArchTest
  static final ArchRule domain_must_not_depend_on_application =
      noClasses()
          .that()
          .resideInAPackage("org.cbioportal.domain..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage("org.cbioportal.application..")
          .because("domain layer must remain independent of application/REST layer");

  @ArchTest
  static final ArchRule domain_must_not_depend_on_infrastructure =
      noClasses()
          .that()
          .resideInAPackage("org.cbioportal.domain..")
          .and()
          .doNotHaveFullyQualifiedName(
              "org.cbioportal.domain.coexpression.repository.CoExpressionRepository")
          .and()
          .doNotHaveFullyQualifiedName(
              "org.cbioportal.domain.coexpression.usecase.FetchCoExpressionsUseCase")
          .should()
          .dependOnClassesThat()
          .resideInAPackage("org.cbioportal.infrastructure..")
          .because(
              "domain layer must depend on repository interfaces, not infrastructure adapters");

  @ArchTest
  static final ArchRule domain_must_not_depend_on_legacy_services_or_persistence =
      classes()
          .that()
          .resideInAPackage("org.cbioportal.domain..")
          .should(
              new ArchCondition<>(
                  "not depend on legacy services or persistence (unless allowlisted)") {
                @Override
                public void check(JavaClass javaClass, ConditionEvents events) {
                  if (DOMAIN_TO_LEGACY_SERVICE_ALLOWLIST.contains(javaClass.getName())
                      || DOMAIN_TO_INFRASTRUCTURE_ALLOWLIST.contains(javaClass.getName())) {
                    return;
                  }
                  javaClass.getDirectDependenciesFromSelf().stream()
                      .filter(
                          dep -> {
                            String targetName = dep.getTargetClass().getName();
                            String pkg = dep.getTargetClass().getPackageName();
                            boolean isLegacyService =
                                pkg.startsWith("org.cbioportal.legacy.service")
                                    && !pkg.startsWith("org.cbioportal.legacy.service.exception")
                                    && !pkg.startsWith("org.cbioportal.legacy.service.util");
                            boolean isLegacyPersistence =
                                pkg.startsWith("org.cbioportal.legacy.persistence")
                                    && !pkg.startsWith("org.cbioportal.legacy.persistence.enums");
                            return (isLegacyService || isLegacyPersistence)
                                && !targetName.equals(javaClass.getName());
                          })
                      .forEach(
                          dep ->
                              events.add(
                                  SimpleConditionEvent.violated(
                                      javaClass,
                                      javaClass.getName()
                                          + " depends on legacy class "
                                          + dep.getTargetClass().getName())));
                }
              })
          .because("domain layer must not introduce new dependencies on legacy services or DAOs");

  @ArchTest
  static final ArchRule application_rest_must_not_depend_on_legacy_services_or_persistence =
      classes()
          .that()
          .resideInAPackage("org.cbioportal.application.rest..")
          .should(
              new ArchCondition<>(
                  "not depend on legacy services or persistence (unless allowlisted)") {
                @Override
                public void check(JavaClass javaClass, ConditionEvents events) {
                  if (APPLICATION_REST_TO_LEGACY_SERVICE_ALLOWLIST.contains(javaClass.getName())) {
                    return;
                  }
                  javaClass.getDirectDependenciesFromSelf().stream()
                      .filter(
                          dep -> {
                            String pkg = dep.getTargetClass().getPackageName();
                            boolean isLegacyService =
                                pkg.startsWith("org.cbioportal.legacy.service")
                                    && !pkg.startsWith("org.cbioportal.legacy.service.exception")
                                    && !pkg.startsWith("org.cbioportal.legacy.service.util");
                            boolean isLegacyPersistence =
                                pkg.startsWith("org.cbioportal.legacy.persistence")
                                    && !pkg.startsWith("org.cbioportal.legacy.persistence.enums");
                            return isLegacyService || isLegacyPersistence;
                          })
                      .forEach(
                          dep ->
                              events.add(
                                  SimpleConditionEvent.violated(
                                      javaClass,
                                      javaClass.getName()
                                          + " depends on legacy class "
                                          + dep.getTargetClass().getName())));
                }
              })
          .because(
              "new application.rest endpoints should delegate to domain use cases, not legacy"
                  + " services (see AGENTS.md)");

  @ArchTest
  static final ArchRule no_new_legacy_web_controllers =
      classes()
          .that()
          .resideInAPackage("org.cbioportal.legacy.web..")
          .and()
          .areAnnotatedWith(RestController.class)
          .or()
          .resideInAPackage("org.cbioportal.legacy.web..")
          .and()
          .areAnnotatedWith(Controller.class)
          .should(
              new ArchCondition<>("be in the existing LEGACY_WEB_CONTROLLERS allowlist") {
                @Override
                public void check(JavaClass javaClass, ConditionEvents events) {
                  if (!LEGACY_WEB_CONTROLLERS.contains(javaClass.getName())) {
                    events.add(
                        SimpleConditionEvent.violated(
                            javaClass,
                            javaClass.getName()
                                + " is a new controller in org.cbioportal.legacy.web. Add new"
                                + " controllers to org.cbioportal.application.rest instead."));
                  }
                }
              })
          .because(
              "new endpoints should be added to org.cbioportal.application.rest rather than"
                  + " org.cbioportal.legacy.web");
}
