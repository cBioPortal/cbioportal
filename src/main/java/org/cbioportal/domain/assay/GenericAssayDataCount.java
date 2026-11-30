package org.cbioportal.domain.assay;

import java.io.Serializable;

public record GenericAssayDataCount(String value, int count) implements Serializable {}
