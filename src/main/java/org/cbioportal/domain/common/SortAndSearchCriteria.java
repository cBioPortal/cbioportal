package org.cbioportal.domain.common;

public record SortAndSearchCriteria(
    String searchTerm,
    String sortField,
    String sortOrder,
    int pageNumber,
    int pageSize) {

  public static final SortAndSearchCriteria NONE =
      new SortAndSearchCriteria(null, null, "ASC", 0, 0);

  public boolean isSearchable() {
    return searchTerm != null && !searchTerm.isBlank();
  }

  public boolean isSortable() {
    return sortField != null && !sortField.isBlank();
  }

  public boolean isPaginated() {
    return pageSize > 0 && pageNumber >= 0;
  }

  public int offset() {
    return pageSize > 0 && pageNumber > 0 ? pageNumber * pageSize : 0;
  }

  public String normalizedDirection() {
    return "DESC".equalsIgnoreCase(sortOrder) ? "DESC" : "ASC";
  }
}