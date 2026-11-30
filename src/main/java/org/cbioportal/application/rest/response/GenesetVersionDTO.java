package org.cbioportal.application.rest.response;

public record GenesetVersionDTO(
    String externalDataSourceName, String version, String description, String url) {}
