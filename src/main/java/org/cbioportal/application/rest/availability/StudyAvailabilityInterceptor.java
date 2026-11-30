package org.cbioportal.application.rest.availability;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.regex.Pattern;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.cbioportal.domain.common.StudyTokenUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

public class StudyAvailabilityInterceptor implements MethodInterceptor {

  @FunctionalInterface
  public interface UnavailableStudyMapSupplier {
    Map<String, String> get();
  }

  private static final Logger log = LoggerFactory.getLogger(StudyAvailabilityInterceptor.class);
  private static final Pattern BASE64 = Pattern.compile("^[A-Za-z0-9+/]+={0,2}$");

  private final UnavailableStudyMapSupplier unavailableStudyIdByIdentifier;
  private final ObjectMapper objectMapper = new ObjectMapper();

  public StudyAvailabilityInterceptor(UnavailableStudyMapSupplier unavailableStudyIdByIdentifier) {
    this.unavailableStudyIdByIdentifier = unavailableStudyIdByIdentifier;
  }

  @Override
  public Object invoke(MethodInvocation invocation) throws Throwable {
    Map<String, String> unavailable = unavailableStudyIdByIdentifier.get();
    if (!unavailable.isEmpty()) {
      Method method = invocation.getMethod();
      Object[] args = invocation.getArguments();
      for (int i = 0; i != args.length; i++) {
        if (args[i] != null && isIdentifyingInput(new MethodParameter(method, i))) {
          String studyId = findUnavailableStudy(args[i], unavailable);
          if (studyId != null) {
            throw new StudyUnavailableException(studyId);
          }
        }
      }
    }
    return invocation.proceed();
  }

  private static boolean isIdentifyingInput(MethodParameter parameter) {
    if (parameter.hasParameterAnnotation(SearchKeyword.class)) {
      return false;
    }
    return parameter.hasParameterAnnotation(RequestParam.class)
        || parameter.hasParameterAnnotation(PathVariable.class)
        || parameter.hasParameterAnnotation(RequestBody.class)
        || parameter.hasParameterAnnotation(RequestAttribute.class);
  }

  private String findUnavailableStudy(Object arg, Map<String, String> unavailable) {
    if (arg instanceof String text) {
      return match(text, unavailable);
    }
    if (arg instanceof Number || arg instanceof Boolean || arg instanceof Enum) {
      return null;
    }
    JsonNode root;
    try {
      root = objectMapper.valueToTree(arg);
    } catch (IllegalArgumentException e) {
      log.debug("Cannot inspect {} for study availability: {}", arg.getClass(), e.toString());
      return null;
    }
    Deque<JsonNode> pending = new ArrayDeque<>();
    pending.push(root);
    while (!pending.isEmpty()) {
      JsonNode node = pending.pop();
      if (node.isTextual()) {
        String studyId = match(node.textValue(), unavailable);
        if (studyId != null) {
          return studyId;
        }
      } else if (node.isContainerNode()) {
        node.elements().forEachRemaining(pending::push);
      }
    }
    return null;
  }

  private static String match(String text, Map<String, String> unavailable) {
    String studyId = unavailable.get(text);
    return studyId != null ? studyId : matchUniqueKey(text, unavailable);
  }

  private static String matchUniqueKey(String text, Map<String, String> unavailable) {
    if (!BASE64.matcher(text).matches()) {
      return null;
    }
    try {
      StudyTokenUtils.DecodedUniqueKey decoded = StudyTokenUtils.decodeBase64Key(text);
      return unavailable.get(decoded.studyId());
    } catch (IllegalArgumentException e) {
      return null;
    }
  }
}
