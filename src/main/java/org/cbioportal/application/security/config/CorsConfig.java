package org.cbioportal.application.security.config;

import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebSecurity
public class CorsConfig {

  @Value("${security.cors.allowed-origins:}")
  private String allowedOrigins;

  @Value("${security.cors.allow-credentials:false}")
  private boolean allowCredentials;

  @Bean
  public CorsConfigurationSource corsConfigurationSource() {
    List<String> parsedAllowedOrigins =
        Arrays.stream(allowedOrigins.split(","))
            .map(String::trim)
            .filter(origin -> !origin.isEmpty())
            .toList();
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    if (parsedAllowedOrigins.isEmpty()) {
      return source;
    }

    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOrigins(parsedAllowedOrigins);
    configuration.setAllowCredentials(allowCredentials && !parsedAllowedOrigins.contains("*"));
    configuration.setAllowedMethods(List.of("GET", "POST", "HEAD", "OPTIONS"));
    configuration.setAllowedHeaders(
        List.of(
            "user-agent",
            "Origin",
            "Accept",
            "X-Requested-With",
            "Content-Type",
            "Authorization",
            "Access-Control-Request-Method",
            "Access-Control-Request-Headers",
            "Content-Encoding",
            "X-Proxy-User-Agreement",
            "x-current-url"));
    configuration.setExposedHeaders(List.of("total-count", "sample-count", "elapsed-time"));
    source.registerCorsConfiguration("/**", configuration);
    return source;
  }
}
