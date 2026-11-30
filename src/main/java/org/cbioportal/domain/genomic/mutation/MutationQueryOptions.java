package org.cbioportal.domain.genomic.mutation;

import java.io.Serializable;
import org.cbioportal.domain.common.ProjectionType;

public record MutationQueryOptions(
    ProjectionType projection,
    int pageSize,
    int pageNumber,
    String sortBy,
    String direction,
    boolean snpOnly)
    implements Serializable {

  public static MutationQueryOptions defaults(ProjectionType projection) {
    return new MutationQueryOptions(projection, 0, 0, null, "ASC", false);
  }

  public int offset() {
    return pageSize > 0 && pageNumber > 0 ? pageNumber * pageSize : 0;
  }
}
