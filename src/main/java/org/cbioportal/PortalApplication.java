package org.cbioportal;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.PropertySource;
import org.springframework.context.annotation.PropertySources;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@SpringBootApplication
@PropertySources({
  @PropertySource(ignoreResourceNotFound = true, value = "classpath:application.properties"),
  @PropertySource(ignoreResourceNotFound = true, value = "classpath:security.properties"),
  @PropertySource(ignoreResourceNotFound = true, value = "classpath:maven.properties"),
  @PropertySource(ignoreResourceNotFound = true, value = "classpath:git.properties"),
  @PropertySource(ignoreResourceNotFound = true, value = "classpath:springdoc.properties")
})
@EnableTransactionManagement
public class PortalApplication {
  public static void main(String[] args) {
    // Avoid 45-50s macOS IPv6 reverse-DNS hang in
    // ClickHouseHttpClient.getLocalHost()
    System.setProperty("java.net.preferIPv4Stack", "true");
    SpringApplication.run(PortalApplication.class, args);
  }
}
