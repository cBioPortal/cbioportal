package org.cbioportal.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebAppConfig implements WebMvcConfigurer {

  @Value("${springdoc.swagger-ui.path:/swagger-ui.html}")
  private String swaggerRedirectUrl;

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    registry.addResourceHandler("/images/**").addResourceLocations("classpath:/webapp/images/");
    registry.addResourceHandler("/reactapp/**").addResourceLocations("classpath:/reactapp/");
    registry.addResourceHandler("/js/**").addResourceLocations("classpath:/js/");
  }

  @Override
  public void addViewControllers(ViewControllerRegistry registry) {
    registry.addRedirectViewController("/api", swaggerRedirectUrl);
    registry.addRedirectViewController("/installations", "https://installationmap.netlify.app/");
    registry.addRedirectViewController(
        "/tutorials", "https://docs.cbioportal.org/user-guide/overview/#tutorial-slides");
    registry.addRedirectViewController("/oql", "https://docs.cbioportal.org/user-guide/oql/");
    registry.addRedirectViewController("/donate", "https://docs.cbioportal.org/donate/");

    //    List<String> endpoints =
    //        List.of(
    //            "/",
    //            "/results/*",
    //            "/results**",
    //            "/results/comparison/*",
    //            "/results/pathways/*",
    //            "/patient/*",
    //            "/patient**",
    //            "/study/*",
    //            "/study",
    //            "/mutation_mapper/*",
    //            "/mutation_mapper",
    //            "/index.do/*",
    //            "/case.do/*",
    //            "/loading/*",
    //            "/comparison",
    //            "/comparison/*",
    //            "/restore",
    //            "/index.do**",
    //            "/oncoprinter**",
    //            "/encodedRedirect",
    //            "/datasets**",
    //            "/ln**",
    //            "/webAPI**",
    //            "/news**",
    //            "/visualize**",
    //            "/oncotree2genes**",
    //            "/wsi/patient/*");
    //
    //    // Directly render the Thymeleaf 'index' template for all front-end routes without
    // forwarding loops
    //    endpoints.forEach(route -> registry.addViewController(route).setViewName("index"));
  }
}
