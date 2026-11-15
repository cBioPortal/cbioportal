package org.cbioportal.application.security.util;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

public final class GrantedAuthorityUtil {

  private static final String PREFIX_RESOURCE_ROLE = "ROLE_";

  private GrantedAuthorityUtil() {}

  public static Collection<GrantedAuthority> generateGrantedAuthoritiesFromRoles(
      Collection<String> roles) {
    if (roles == null || roles.isEmpty()) {
      return List.of();
    }
    return roles.stream()
        .filter(role -> role != null && !role.isBlank())
        .map(
            role ->
                new SimpleGrantedAuthority(
                    role.startsWith(PREFIX_RESOURCE_ROLE) ? role : PREFIX_RESOURCE_ROLE + role))
        .collect(Collectors.toSet());
  }
}