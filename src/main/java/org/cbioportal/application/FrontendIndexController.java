package org.cbioportal.application;

import static org.cbioportal.application.service.FrontendPropertiesServiceImpl.FrontendProperty;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import org.cbioportal.application.service.FrontendPropertiesService;
import org.json.simple.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.core.env.Environment;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class FrontendIndexController {

  private final Environment environment;
  private final BuildProperties buildProperties;

  @Autowired private FrontendPropertiesService frontendPropertiesService;

  private final ObjectMapper mapper = new ObjectMapper();

  @Value("${cbioportal.url:}")
  private String configuredCbioportalUrl;

  @Value("${frontend.url:}")
  private String configuredFrontendUrl;

  public FrontendIndexController(
      Environment environment,
      org.springframework.beans.factory.ObjectProvider<BuildProperties> buildPropertiesProvider) {
    this.environment = environment;
    this.buildProperties = buildPropertiesProvider.getIfAvailable();
  }

  private Map<String, Object> getFrontendProperties(
      HttpServletRequest request, Authentication authentication) {
    String serverHost = request.getServerName();
    int serverPort = request.getServerPort();
    String scheme = request.getScheme();
    boolean isStandardPort =
        ("http".equals(scheme) && serverPort == 80)
            || ("https".equals(scheme) && serverPort == 443);
    String baseUrl = serverHost + (isStandardPort ? "" : ":" + serverPort);

    Map<String, Object> properties = new HashMap<>();

    Map<String, String> originalProperties = frontendPropertiesService.getFrontendProperties();

    for (Map.Entry<String, String> entry : originalProperties.entrySet()) {
      String value = entry.getValue();
      if (value != null && (value.equalsIgnoreCase("true") || value.equalsIgnoreCase("false"))) {
        properties.put(entry.getKey(), Boolean.valueOf(value));
      } else {
        properties.put(entry.getKey(), value);
      }
    }
    properties.put("base_url", baseUrl);
    properties.put(
        "user_email_address", authentication != null ? authentication.getName() : "anonymousUser");
    properties.put(
        "user_display_name", authentication != null ? authentication.getName() : "anonymousUser");
    return properties;
  }

  @GetMapping({
    "/",
    "/study",
    "/study/**",
    "/results",
    "/results/**",
    "/patient",
    "/patient/**",
    "/mutation_mapper",
    "/mutation_mapper/**",
    "/comparison",
    "/comparison/**",
    "/loading",
    "/loading/**",
    "/restore",
    "/restore/**",
    "/encodedRedirect",
    "/encodedRedirect/**",
    "/index.do",
    "/index.do/**",
    "/case.do",
    "/case.do/**",
    "/oncoprinter",
    "/oncoprinter/**",
    "/datasets",
    "/datasets/**",
    "/ln",
    "/ln/**",
    "/webAPI",
    "/webAPI/**",
    "/news",
    "/news/**",
    "/visualize",
    "/visualize/**",
    "/oncotree2genes",
    "/oncotree2genes/**",
    "/wsi",
    "/wsi/**"
  })
  public String renderIndex(HttpServletRequest request, Authentication authentication, Model model)
      throws JsonProcessingException {
    SimpleModule simpleModule = new SimpleModule();
    simpleModule.addSerializer(String.class, new CustomFrontendPropertiesSerializer());
    mapper.registerModule(simpleModule);

    JSONObject postData = new JSONObject();

    // String baseUrl = requestUtils.getBaseUrl(request);
    // JSONObject postData = requestUtils.getPostData(request);

    model.addAttribute(
        "propertiesJson",
        mapper.writeValueAsString(getFrontendProperties(request, authentication)));
    model.addAttribute("frontendUrl", configuredFrontendUrl);
    model.addAttribute("baseUrl", "localhost:8081");
    model.addAttribute("contextPath", request.getContextPath());
    model.addAttribute(
        "appVersion", frontendPropertiesService.getFrontendProperty(FrontendProperty.app_version));
    model.addAttribute("postData", postData.isEmpty() ? "undefined" : postData);
    model.addAttribute(
        "googleTagManagerId",
        frontendPropertiesService.getFrontendProperty(FrontendProperty.google_tag_manager_id));

    return "index";
  }

  public static class CustomFrontendPropertiesSerializer extends JsonSerializer<String> {
    @Override
    public void serialize(
        String value, JsonGenerator jsonGenerator, SerializerProvider serializerProvider)
        throws IOException {
      if ("true".equalsIgnoreCase(value) || "false".equalsIgnoreCase((value))) {
        jsonGenerator.writeBoolean("true".equalsIgnoreCase(value));
      } else if (value != null) {
        jsonGenerator.writeString(value);
      } else {
        jsonGenerator.writeNull();
      }
    }
  }
}
