package org.cbioportal;

import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
public class SchemaVersionChecker implements ApplicationRunner {

  private static final Logger logger = LoggerFactory.getLogger(SchemaVersionChecker.class);

  private static final String SELECT_SCHEMA_VERSION_SQL =
      """
      SELECT db_schema_version
      FROM info
      LIMIT 1
      SETTINGS use_query_cache = 1
      """;

  private final JdbcClient jdbcClient;
  private final String expectedDbSchemaVersion;
  private final boolean suppressSchemaVersionMismatchErrors;

  public SchemaVersionChecker(
      JdbcClient jdbcClient,
      @Value("${db.version:}") String expectedDbSchemaVersion,
      @Value("${db.suppress_schema_version_mismatch_errors:false}")
          boolean suppressSchemaVersionMismatchErrors) {
    this.jdbcClient = jdbcClient;
    this.expectedDbSchemaVersion = expectedDbSchemaVersion;
    this.suppressSchemaVersionMismatchErrors = suppressSchemaVersionMismatchErrors;
  }

  @Override
  public void run(ApplicationArguments args) {
    Optional<String> actualVersionOpt =
        jdbcClient
            .sql(SELECT_SCHEMA_VERSION_SQL)
            .query((rs, rowNum) -> rs.getString(1)) // 1: db_schema_version
            .optional();

    if (actualVersionOpt.isEmpty() || actualVersionOpt.get().isBlank()) {
      failOrWarn(
          "Could not read db_schema_version from the database. The database may not be "
              + "initialized, or the info table's db_schema_version column is unexpectedly empty.");
      return;
    }

    String actualDbSchemaVersion = actualVersionOpt.get();
    if (actualDbSchemaVersion.equals(expectedDbSchemaVersion)) {
      return;
    }

    failOrWarn(
        String.format(
            "Database schema version mismatch: the database is at db_schema_version '%s', but "
                + "this cBioPortal build expects '%s'. Run "
                + "db-scripts/clickhouse/migrate/migrate_db.py against your database to upgrade "
                + "it, or downgrade the cBioPortal build to a version compatible with '%s'.",
            actualDbSchemaVersion, expectedDbSchemaVersion, actualDbSchemaVersion));
  }

  private void failOrWarn(String problem) {
    String message =
        problem
            + " To allow the application to start anyway (which can result in silent errors and "
            + "data distortion), set db.suppress_schema_version_mismatch_errors=true.";

    if (suppressSchemaVersionMismatchErrors) {
      logger.warn(message);
      return;
    }

    throw new SchemaVersionMismatchException(message);
  }

  public static class SchemaVersionMismatchException extends RuntimeException {
    public SchemaVersionMismatchException(String message) {
      super(message);
    }
  }
}
