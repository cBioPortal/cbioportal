package org.cbioportal.domain.treatment;

import java.io.Serializable;

public record PatientTreatment(String treatment, int count) implements Serializable {}
