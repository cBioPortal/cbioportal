package org.cbioportal.application.security.config;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.cbioportal.application.security.util.ClaimRoleExtractorUtil;
import org.cbioportal.application.security.util.GrantedAuthorityUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.authority.mapping.GrantedAuthoritiesMapper;
import org.springframework.security.oauth2.client.oidc.web.logout.OidcClientInitiatedLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.security.oauth2.core.user.OAuth2UserAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;

@Configuration
@ConditionalOnBean(ClientRegistrationRepository.class)
public class OAuth2SecurityConfig {

  private static final String LOGIN_URL = "/login";

  @Value("${spring.security.oauth2.client.jwt-roles-path:resource_access::cbioportal::roles}")
  private String jwtRolesPath;

  @Bean
  @Order(1)
  public SecurityFilterChain webOAuth2SecurityFilterChain(
      HttpSecurity http, ClientRegistrationRepository clientRegistrationRepository)
      throws Exception {
    http.csrf(AbstractHttpConfigurer::disable)
        .cors(Customizer.withDefaults())
        .authorizeHttpRequests(
            authorize ->
                authorize
                    .requestMatchers("/api/health", LOGIN_URL, "/images/**")
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .oauth2Login(
            login ->
                login
                    .loginPage(LOGIN_URL)
                    .userInfoEndpoint(
                        userInfo -> userInfo.userAuthoritiesMapper(userAuthoritiesMapper()))
                    .failureUrl(LOGIN_URL + "?logout_failure"))
        .logout(
            logout ->
                logout.logoutSuccessHandler(
                    oidcLogoutSuccessHandler(clientRegistrationRepository)));
    return http.build();
  }

  private GrantedAuthoritiesMapper userAuthoritiesMapper() {
    return authorities -> {
      Set<GrantedAuthority> mappedAuthorities = new HashSet<>();
      for (GrantedAuthority authority : authorities) {
        switch (authority) {
          case OidcUserAuthority oidc -> {
            if (oidc.getUserInfo() != null) {
              addRolesFromClaims(oidc.getUserInfo().getClaims(), mappedAuthorities);
            }
            if (oidc.getIdToken() != null) {
              addRolesFromClaims(oidc.getIdToken().getClaims(), mappedAuthorities);
            }
          }
          case OAuth2UserAuthority oauth2 ->
              addRolesFromClaims(oauth2.getAttributes(), mappedAuthorities);
          case SimpleGrantedAuthority simple -> mappedAuthorities.add(simple);
          default -> {}
        }
      }
      return mappedAuthorities;
    };
  }

  private void addRolesFromClaims(
      Map<String, Object> claims, Set<GrantedAuthority> mappedAuthorities) {
    if (claims == null || claims.isEmpty()) {
      return;
    }
    Collection<String> roles = ClaimRoleExtractorUtil.extractClientRoles(claims, jwtRolesPath);
    mappedAuthorities.addAll(GrantedAuthorityUtil.generateGrantedAuthoritiesFromRoles(roles));
  }

  private LogoutSuccessHandler oidcLogoutSuccessHandler(
      ClientRegistrationRepository clientRegistrationRepository) {
    OidcClientInitiatedLogoutSuccessHandler handler =
        new OidcClientInitiatedLogoutSuccessHandler(clientRegistrationRepository);
    handler.setPostLogoutRedirectUri("{baseUrl}");
    handler.setDefaultTargetUrl(LOGIN_URL + "?logout_success");
    return handler;
  }
}
