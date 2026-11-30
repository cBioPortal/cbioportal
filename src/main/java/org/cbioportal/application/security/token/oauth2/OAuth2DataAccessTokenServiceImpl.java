package org.cbioportal.application.security.token.oauth2;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

/**
 * Spring 6 RestClient + JwtDecoder implementation for back-channel OIDC offline token exchange.
 * Zero RestTemplate, zero legacy org.springframework.security.jwt.JwtHelper.
 */
@Service
@ConditionalOnProperty(name = "dat.method", havingValue = "oauth2")
public class OAuth2DataAccessTokenServiceImpl {

  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

  private final RestClient restClient;
  private final JwtDecoder jwtDecoder;
  private final String issuer;
  private final String clientId;
  private final String clientSecret;
  private final String accessTokenUri;
  private final String redirectUri;

  public OAuth2DataAccessTokenServiceImpl(
      RestClient oauth2RestClient,
      JwtDecoder jwtDecoder,
      @Value("${dat.oauth2.issuer:}") String issuer,
      @Value("${dat.oauth2.clientId:}") String clientId,
      @Value("${dat.oauth2.clientSecret:}") String clientSecret,
      @Value("${dat.oauth2.accessTokenUri:}") String accessTokenUri,
      @Value("${dat.oauth2.redirectUri:}") String redirectUri) {
    this.restClient = oauth2RestClient;
    this.jwtDecoder = jwtDecoder;
    this.issuer = issuer;
    this.clientId = clientId;
    this.clientSecret = clientSecret;
    this.accessTokenUri = accessTokenUri;
    this.redirectUri = redirectUri;
  }

  public OfflineDataAccessToken createDataAccessToken(String accessCode) {
    MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
    formData.add("grant_type", "authorization_code");
    formData.add("code", accessCode);
    formData.add("client_id", clientId);
    formData.add("client_secret", clientSecret);
    formData.add("redirect_uri", redirectUri);
    formData.add("scope", "openid offline_access");

    String responseBody =
        restClient
            .post()
            .uri(accessTokenUri)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(formData)
            .retrieve()
            .body(String.class);

    try {
      JsonNode json = OBJECT_MAPPER.readTree(responseBody);
      JsonNode refreshTokenNode = json.get("refresh_token");
      if (refreshTokenNode == null || refreshTokenNode.asText().isBlank()) {
        throw new BadCredentialsException("No refresh_token returned for access_code");
      }
      return new OfflineDataAccessToken(refreshTokenNode.asText());
    } catch (BadCredentialsException e) {
      throw e;
    } catch (Exception e) {
      throw new BadCredentialsException(
          "Offline token could not be retrieved using access_code", e);
    }
  }

  public boolean isValid(String rawJwt) {
    try {
      Jwt jwt = jwtDecoder.decode(rawJwt);
      if (issuer != null
          && !issuer.isBlank()
          && (jwt.getIssuer() == null || !issuer.equals(jwt.getIssuer().toString()))) {
        throw new BadCredentialsException("Wrong issuer found in token");
      }
      if (clientId != null
          && !clientId.isBlank()
          && (jwt.getAudience() == null || !jwt.getAudience().contains(clientId))) {
        throw new BadCredentialsException("Wrong audience found in token");
      }
      return true;
    } catch (Exception e) {
      throw new BadCredentialsException("Token is not valid (wrong key, issuer, or audience).", e);
    }
  }

  public String getUsername(String rawJwt) {
    Jwt jwt = jwtDecoder.decode(rawJwt);
    String subject = jwt.getSubject();
    if (subject == null || subject.isBlank()) {
      throw new BadCredentialsException("Subject could not be found in token.");
    }
    return subject;
  }

  public Instant getExpiration(String rawJwt) {
    return jwtDecoder.decode(rawJwt).getExpiresAt();
  }

  public record OfflineDataAccessToken(String token) {}
}
