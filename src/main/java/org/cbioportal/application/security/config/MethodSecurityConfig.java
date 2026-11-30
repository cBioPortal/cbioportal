package org.cbioportal.application.security.config;

import org.cbioportal.application.security.CancerStudyPermissionEvaluator;
import org.cbioportal.application.security.StudySecurityMetadataCache;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.expression.method.DefaultMethodSecurityExpressionHandler;
import org.springframework.security.access.expression.method.MethodSecurityExpressionHandler;

@Configuration
@ConditionalOnProperty(name = "authenticate", havingValue = "true")
public class MethodSecurityConfig {

  @Bean
  public CancerStudyPermissionEvaluator cancerStudyPermissionEvaluator(
      @Value("${app.name:}") String appName,
      @Value("${filter_groups_by_appname:true}") String doFilterGroupsByAppName,
      @Value("${always_show_study_group:PUBLIC}") String alwaysShowCancerStudyGroup,
      StudySecurityMetadataCache studySecurityMetadataCache) {
    return new CancerStudyPermissionEvaluator(
        appName, doFilterGroupsByAppName, alwaysShowCancerStudyGroup, studySecurityMetadataCache);
  }

  @Bean
  public MethodSecurityExpressionHandler methodSecurityExpressionHandler(
      CancerStudyPermissionEvaluator cancerStudyPermissionEvaluator) {
    DefaultMethodSecurityExpressionHandler expressionHandler =
        new DefaultMethodSecurityExpressionHandler();
    expressionHandler.setPermissionEvaluator(cancerStudyPermissionEvaluator);
    return expressionHandler;
  }
}
