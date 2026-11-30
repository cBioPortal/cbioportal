package org.cbioportal.application.security.config;

import java.util.Collection;
import org.cbioportal.application.security.token.RestAuthenticationEntryPoint;
import org.cbioportal.application.security.util.ClaimRoleExtractorUtil;
import org.cbioportal.application.security.util.GrantedAuthorityUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.savedrequest.NullRequestCache;

@Configuration
@ConditionalOnProperty(name = "authenticate", havingValue = "true")
public class ApiSecurityConfig {

  @Value("${spring.security.oauth2.client.jwt-roles-path:resource_access::cbioportal::roles}")
  private String jwtRolesPath;

  @Bean
  @Order(Ordered.HIGHEST_PRECEDENCE)
  public SecurityFilterChain apiSecurityFilterChain(
      HttpSecurity http, RestAuthenticationEntryPoint restAuthenticationEntryPoint)
      throws Exception {
    http.csrf(AbstractHttpConfigurer::disable)
        .cors(Customizer.withDefaults())
        .securityMatcher("/api/**", "/webservice.do")
        .requestCache(cache -> cache.requestCache(new NullRequestCache()))
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            authorize ->
                authorize
                    .requestMatchers(
                        "/api/swagger-resources/**",
                        "/api/swagger-ui.html",
                        "/api/swagger-ui/**",
                        "/api/v3/api-docs/**",
                        "/api/health",
                        "/api/info",
                        "/api/public_virtual_studies/**")
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .oauth2ResourceServer(
            oauth2 ->
                oauth2
                    .authenticationEntryPoint(restAuthenticationEntryPoint)
                    .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())))
        .exceptionHandling(eh -> eh.authenticationEntryPoint(restAuthenticationEntryPoint));

    return http.build();
  }

  @Bean
  public Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter() {
    return jwt -> {
      Collection<String> roles =
          ClaimRoleExtractorUtil.extractClientRoles(jwt.getClaims(), jwtRolesPath);
      Collection<GrantedAuthority> authorities =
          GrantedAuthorityUtil.generateGrantedAuthoritiesFromRoles(roles);
      String principalName = jwt.getClaimAsString("preferred_username");
      if (principalName == null || principalName.isBlank()) {
        principalName = jwt.getSubject();
      }
      return new JwtAuthenticationToken(jwt, authorities, principalName);
    };
  }

  @Bean
  public RestAuthenticationEntryPoint restAuthenticationEntryPoint() {
    return new RestAuthenticationEntryPoint();
  }

  @Bean
  public JwtDecoder jwtDecoder(
      @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri:}") String jwkSetUri) {
    if (jwkSetUri == null || jwkSetUri.isBlank()) {
      // Fallback or default decoder configuration if needed
      return NimbusJwtDecoder.withJwkSetUri(
              "https://your-auth-server.com/realms/your-realm/protocol/openid-connect/certs")
          .build();
    }
    return NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
  }
}
