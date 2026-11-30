package org.cbioportal.application.rest.response;

public record RawJsonPayload(
    @com.fasterxml.jackson.annotation.JsonValue @com.fasterxml.jackson.annotation.JsonRawValue
        String json) {}
