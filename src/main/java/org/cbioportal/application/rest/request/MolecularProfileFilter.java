package org.cbioportal.application.rest.request;

import java.util.List;

public record MolecularProfileFilter(List<String> studyIds, List<String> molecularProfileIds) {}
