package org.cbioportal.application.security.token.oauth2;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class OAuth2TokenDataAccessConfiguration {

  @Bean
  public RestClient oauth2RestClient(RestClient.Builder builder) {
    return builder.build();
  }
}