package org.cbioportal.application.rest.streaming;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SequenceWriter;
import java.util.Iterator;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

public final class JsonStreamingResponseUtil {

  public static final String TOTAL_COUNT_HEADER = "total-count";
  public static final String SAMPLE_COUNT_HEADER = "sample-count";

  private JsonStreamingResponseUtil() {}

  public static <D, R> ResponseEntity<StreamingResponseBody> streamArray(
      ObjectMapper objectMapper,
      Supplier<Stream<D>> domainStreamSupplier,
      Function<D, R> toDtoMapper,
      HttpHeaders headers) {
    StreamingResponseBody body =
        outputStream -> {
          try (Stream<D> domainStream = domainStreamSupplier.get();
              SequenceWriter sequenceWriter =
                  objectMapper.writer().writeValuesAsArray(outputStream)) {
            Iterator<D> iterator = domainStream.iterator();
            while (iterator.hasNext()) {
              sequenceWriter.write(toDtoMapper.apply(iterator.next()));
            }
            sequenceWriter.flush();
          }
        };

    ResponseEntity.BodyBuilder builder =
        ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON);
    if (headers != null && !headers.isEmpty()) {
      builder.headers(headers);
    }
    return builder.body(body);
  }

  public static <R> ResponseEntity<StreamingResponseBody> streamCollection(
      ObjectMapper objectMapper, Iterable<R> items, HttpHeaders headers) {
    StreamingResponseBody body =
        outputStream -> {
          try (SequenceWriter sequenceWriter =
              objectMapper.writer().writeValuesAsArray(outputStream)) {
            for (R item : items) {
              sequenceWriter.write(item);
            }
            sequenceWriter.flush();
          }
        };

    ResponseEntity.BodyBuilder builder =
        ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON);
    if (headers != null && !headers.isEmpty()) {
      builder.headers(headers);
    }
    return builder.body(body);
  }
}
