package org.cbioportal.domain.clinical;

import java.io.Serializable;

public record ClinicalAttributeCount(String attrId, int count) implements Serializable {}
