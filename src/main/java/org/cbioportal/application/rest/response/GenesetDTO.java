package org.cbioportal.application.rest.response;

public record GenesetDTO(
    Long id,
    String name,
    String description,
    String externalDataSourceName,
    String version,
    String refLink) {}
