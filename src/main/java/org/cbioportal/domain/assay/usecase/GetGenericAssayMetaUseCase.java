package org.cbioportal.domain.assay.usecase;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.cbioportal.domain.assay.GenericAssayMeta;
import org.cbioportal.domain.assay.repository.GenericAssayRepository;
import org.cbioportal.domain.common.ProjectionType;
import org.springframework.stereotype.Service;

@Service
public class GetGenericAssayMetaUseCase {

  private final GenericAssayRepository repository;

  public GetGenericAssayMetaUseCase(GenericAssayRepository repository) {
    this.repository = repository;
  }

  public List<GenericAssayMeta> execute(
      List<String> stableIds, List<String> molecularProfileIds, ProjectionType projection) {
    return execute(stableIds, molecularProfileIds, projection, null, null, null);
  }

  public List<GenericAssayMeta> execute(
      List<String> stableIds,
      List<String> molecularProfileIds,
      ProjectionType projection,
      String searchTerm,
      Integer pageSize,
      Integer pageNumber) {
    String normalizedSearchTerm = normalizeSearchTerm(searchTerm);
    Integer offset = pageSize == null || pageNumber == null ? null : pageSize * pageNumber;

    if (molecularProfileIds != null) {
      List<String> sortedProfileIds = molecularProfileIds.stream().distinct().sorted().toList();
      if (sortedProfileIds.isEmpty()) {
        return List.of();
      }
      if (projection == ProjectionType.ID) {
        List<String> filteredIds =
            resolveFilteredIdsByProfileIds(sortedProfileIds, stableIds, normalizedSearchTerm);
        return pageIds(filteredIds, pageSize, pageNumber).stream()
            .map(GenericAssayMeta::new)
            .toList();
      }
      return repository.getGenericAssayMetaByProfileIds(
          sortedProfileIds, stableIds, normalizedSearchTerm, pageSize, offset);
    }

    if (stableIds == null || stableIds.isEmpty()) {
      return List.of();
    }

    List<String> distinctStableIds = stableIds.stream().distinct().toList();
    if (projection == ProjectionType.ID) {
      return pageIds(
              filterIdsBySearchTerm(distinctStableIds, normalizedSearchTerm), pageSize, pageNumber)
          .stream()
          .map(GenericAssayMeta::new)
          .toList();
    }

    return repository.getGenericAssayMetaByStableIds(
        distinctStableIds, normalizedSearchTerm, pageSize, offset);
  }

  public int count(
      List<String> stableIds,
      List<String> molecularProfileIds,
      ProjectionType projection,
      String searchTerm) {
    String normalizedSearchTerm = normalizeSearchTerm(searchTerm);

    if (molecularProfileIds != null) {
      List<String> sortedProfileIds = molecularProfileIds.stream().distinct().sorted().toList();
      if (sortedProfileIds.isEmpty()) {
        return 0;
      }
      if (projection == ProjectionType.ID) {
        return resolveFilteredIdsByProfileIds(sortedProfileIds, stableIds, normalizedSearchTerm)
            .size();
      }
      return repository.countGenericAssayMetaByProfileIds(
          sortedProfileIds, stableIds, normalizedSearchTerm);
    }

    if (stableIds == null || stableIds.isEmpty()) {
      return 0;
    }

    List<String> distinctStableIds = stableIds.stream().distinct().toList();
    if (projection == ProjectionType.ID) {
      return filterIdsBySearchTerm(distinctStableIds, normalizedSearchTerm).size();
    }
    return repository.countGenericAssayMetaByStableIds(distinctStableIds, normalizedSearchTerm);
  }

  private static String normalizeSearchTerm(String searchTerm) {
    return (searchTerm == null || searchTerm.isBlank()) ? null : searchTerm.trim();
  }

  private static boolean containsSearchText(String value, String searchTerm) {
    return searchTerm == null
        || (value != null
            && value.toLowerCase(Locale.ROOT).contains(searchTerm.toLowerCase(Locale.ROOT)));
  }

  private static List<String> filterIdsBySearchTerm(
      Collection<String> ids, String normalizedSearchTerm) {
    return ids.stream().filter(id -> containsSearchText(id, normalizedSearchTerm)).toList();
  }

  private List<String> resolveFilteredIdsByProfileIds(
      List<String> sortedProfileIds, List<String> stableIds, String normalizedSearchTerm) {
    Set<String> resolvedIds =
        new LinkedHashSet<>(repository.getGenericAssayStableIdsByProfileIds(sortedProfileIds));
    if (stableIds != null) {
      resolvedIds.retainAll(new HashSet<>(stableIds));
    }
    return filterIdsBySearchTerm(resolvedIds, normalizedSearchTerm);
  }

  private static List<String> pageIds(List<String> ids, Integer pageSize, Integer pageNumber) {
    if (pageSize == null || pageNumber == null) {
      return ids;
    }
    int offset = pageSize * pageNumber;
    if (offset >= ids.size()) {
      return List.of();
    }
    return ids.subList(offset, Math.min(offset + pageSize, ids.size()));
  }
}
