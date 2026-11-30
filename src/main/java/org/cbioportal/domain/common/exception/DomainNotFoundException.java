package org.cbioportal.domain.common.exception;

public abstract class DomainNotFoundException extends RuntimeException {

  protected DomainNotFoundException(String message) {
    super(message);
  }
}
