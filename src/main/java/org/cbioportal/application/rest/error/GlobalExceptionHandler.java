package org.cbioportal.application.rest.error;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ElementKind;
import jakarta.validation.Path;
import java.util.Iterator;
import java.util.NoSuchElementException;
import org.cbioportal.application.rest.availability.StudyUnavailableException;
import org.cbioportal.domain.common.exception.DomainNotFoundException;
import org.cbioportal.domain.common.exception.GeneNotFoundException;
import org.cbioportal.domain.common.exception.GeneWithMultipleEntrezIdsException;
import org.cbioportal.domain.common.exception.MolecularProfileNotFoundException;
import org.cbioportal.domain.common.exception.PatientNotFoundException;
import org.cbioportal.domain.common.exception.SampleListNotFoundException;
import org.cbioportal.domain.common.exception.SampleNotFoundException;
import org.cbioportal.domain.common.exception.StudyNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice("org.cbioportal.application.rest")
public class GlobalExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(StudyNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleStudyNotFound(StudyNotFoundException ex) {
    return new ResponseEntity<>(
        new ErrorResponse("Study not found: " + ex.studyId()), HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(PatientNotFoundException.class)
  public ResponseEntity<ErrorResponse> handlePatientNotFound(PatientNotFoundException ex) {
    return new ResponseEntity<>(
        new ErrorResponse("Patient not found in study " + ex.studyId() + ": " + ex.patientId()),
        HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(SampleNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleSampleNotFound(SampleNotFoundException ex) {
    return new ResponseEntity<>(
        new ErrorResponse("Sample not found in study " + ex.studyId() + ": " + ex.sampleId()),
        HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(SampleListNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleSampleListNotFound(SampleListNotFoundException ex) {
    return new ResponseEntity<>(
        new ErrorResponse("Sample list not found: " + ex.sampleListId()), HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(MolecularProfileNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleMolecularProfileNotFound(
      MolecularProfileNotFoundException ex) {
    return new ResponseEntity<>(
        new ErrorResponse("Molecular profile not found: " + ex.molecularProfileId()),
        HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(GeneNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleGeneNotFound(GeneNotFoundException ex) {
    return new ResponseEntity<>(
        new ErrorResponse("Gene not found: " + ex.geneIdentifier()), HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(DomainNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleDomainNotFound(DomainNotFoundException ex) {
    return new ResponseEntity<>(new ErrorResponse(ex.getMessage()), HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(GeneWithMultipleEntrezIdsException.class)
  public ResponseEntity<ErrorResponse> handleGeneWithMultipleEntrezIds(
      GeneWithMultipleEntrezIdsException ex) {
    return new ResponseEntity<>(
        new ErrorResponse("Gene data error: multiple Entrez gene IDs for " + ex.hugoSymbol()),
        HttpStatus.INTERNAL_SERVER_ERROR);
  }

  @ExceptionHandler(UnsupportedOperationException.class)
  public ResponseEntity<ErrorResponse> handleUnsupportedOperation() {
    return new ResponseEntity<>(
        new ErrorResponse("Requested API is not implemented yet"), HttpStatus.NOT_IMPLEMENTED);
  }

  @ExceptionHandler(MissingServletRequestParameterException.class)
  public ResponseEntity<ErrorResponse> handleMissingServletRequestParameter(
      MissingServletRequestParameterException ex) {
    return new ResponseEntity<>(
        new ErrorResponse("Request parameter is missing: " + ex.getParameterName()),
        HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(TypeMismatchException.class)
  public ResponseEntity<ErrorResponse> handleTypeMismatch(TypeMismatchException ex) {
    return new ResponseEntity<>(
        new ErrorResponse("Request parameter type mismatch: " + ex.getMostSpecificCause()),
        HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ErrorResponse> handleHttpMessageNotReadable(
      HttpMessageNotReadableException ex) {
    return new ResponseEntity<>(
        new ErrorResponse("There is an error in the JSON format of the request payload"),
        HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex) {
    ConstraintViolation<?> violation = ex.getConstraintViolations().iterator().next();
    Iterator<Path.Node> iterator = violation.getPropertyPath().iterator();
    String parameterName = null;
    while (iterator.hasNext()) {
      Path.Node node = iterator.next();
      if (node.getKind() == ElementKind.PARAMETER) {
        parameterName = node.getName();
        break;
      }
    }
    String message =
        parameterName != null
            ? parameterName + " " + violation.getMessage()
            : violation.getMessage();
    return new ResponseEntity<>(new ErrorResponse(message), HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ErrorResponse> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex) {
    FieldError fieldError = ex.getBindingResult().getFieldError();
    if (fieldError != null) {
      return new ResponseEntity<>(
          new ErrorResponse(fieldError.getField() + " " + fieldError.getDefaultMessage()),
          HttpStatus.BAD_REQUEST);
    }
    ObjectError globalError = ex.getBindingResult().getGlobalError();
    if (globalError != null) {
      return new ResponseEntity<>(
          new ErrorResponse(globalError.getObjectName() + " " + globalError.getDefaultMessage()),
          HttpStatus.BAD_REQUEST);
    }
    return new ResponseEntity<>(
        new ErrorResponse("Request payload failed validation"), HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(StudyUnavailableException.class)
  public ResponseEntity<ErrorResponse> handleStudyUnavailable(StudyUnavailableException ex) {
    return new ResponseEntity<>(
        new ErrorResponse(
            "Study " + ex.getStudyId() + " is being updated. Please check back later."),
        HttpStatus.LOCKED);
  }

  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<ErrorResponse> handleAccessDeniedException(AccessDeniedException ex) {
    return new ResponseEntity<>(
        new ErrorResponse("Access to the specified resource has been forbidden"),
        HttpStatus.FORBIDDEN);
  }

  @ExceptionHandler(BadSqlGrammarException.class)
  public ResponseEntity<ErrorResponse> handleBadSqlGrammar(BadSqlGrammarException ex) {
    log.error("SQL grammar exception", ex);
    return new ResponseEntity<>(
        new ErrorResponse(
            "SQL exception. If you are a maintainer of this instance, see logs for details."),
        HttpStatus.INTERNAL_SERVER_ERROR);
  }

  @ExceptionHandler(NoSuchElementException.class)
  public ResponseEntity<ErrorResponse> handleNoSuchElementException(NoSuchElementException ex) {
    return new ResponseEntity<>(new ErrorResponse(ex.getMessage()), HttpStatus.NOT_FOUND);
  }
}
