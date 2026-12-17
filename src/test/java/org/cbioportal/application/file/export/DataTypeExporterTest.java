package org.cbioportal.application.file.export;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.Closeable;
import java.io.StringWriter;
import java.io.Writer;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SequencedMap;
import java.util.Set;
import org.cbioportal.application.file.export.exporters.DataTypeExporter;
import org.cbioportal.application.file.export.exporters.ExportDetails;
import org.cbioportal.application.file.model.GeneticDatatypeMetadata;
import org.cbioportal.application.file.utils.FileWriterFactory;
import org.junit.Test;

public class DataTypeExporterTest {

  private static final class CloseableRowIterator
      implements Iterator<SequencedMap<String, String>>, Closeable {
    private final Iterator<SequencedMap<String, String>> delegate;

    private CloseableRowIterator(List<SequencedMap<String, String>> rows) {
      this.delegate = rows.iterator();
    }

    @Override
    public boolean hasNext() {
      return delegate.hasNext();
    }

    @Override
    public SequencedMap<String, String> next() {
      return delegate.next();
    }

    @Override
    public void close() {}
  }

  private static final class InMemoryFileWriterFactory implements FileWriterFactory {
    private final Map<String, StringWriter> writers = new HashMap<>();
    private String basePath = "";

    @Override
    public void setBasePath(String basePath) {
      this.basePath = basePath;
    }

    @Override
    public String getBasePath() {
      return basePath;
    }

    @Override
    public Writer newWriter(String name) {
      StringWriter writer = new StringWriter();
      writers.put(name, writer);
      return writer;
    }

    @Override
    public void fail(Exception e) {
      throw new AssertionError("Unexpected failure", e);
    }

    private String contentOf(String name) {
      return writers.get(name).toString();
    }
  }

  private static GeneticDatatypeMetadata metadata(
      String studyId, String alterationType, String datatype) {
    return new GeneticDatatypeMetadata() {
      @Override
      public String getCancerStudyIdentifier() {
        return studyId;
      }

      @Override
      public String getGeneticAlterationType() {
        return alterationType;
      }

      @Override
      public String getDatatype() {
        return datatype;
      }
    };
  }

  private static DataTypeExporter<GeneticDatatypeMetadata, CloseableRowIterator> exporterWith(
      Optional<GeneticDatatypeMetadata> metadataOptional, List<SequencedMap<String, String>> rows) {
    return new DataTypeExporter<>() {
      @Override
      protected Optional<GeneticDatatypeMetadata> getMetadata(
          String studyId, Set<String> sampleIds) {
        return metadataOptional;
      }

      @Override
      protected CloseableRowIterator getData(String studyId, Set<String> sampleIds) {
        return new CloseableRowIterator(rows);
      }
    };
  }

  @Test
  public void testExportDataSuccess() {
    SequencedMap<String, String> row = new LinkedHashMap<>();
    row.put("Hugo_Symbol", "TP53");
    var exporter =
        exporterWith(Optional.of(metadata("study_a", "MUTATION_EXTENDED", "MAF")), List.of(row));
    var writerFactory = new InMemoryFileWriterFactory();

    boolean exported = exporter.exportData(writerFactory, new ExportDetails("study_a"));

    assertTrue(exported);
    assertTrue(
        writerFactory
            .contentOf("meta_mutation_extended_maf.txt")
            .contains("cancer_study_identifier: study_a\n"));
    assertEquals("TP53\n", writerFactory.contentOf("data_mutation_extended_maf.txt"));
  }

  @Test
  public void testExportDataSkipsWhenMetadataMissing() {
    var exporter = exporterWith(Optional.empty(), Collections.emptyList());
    var writerFactory = new InMemoryFileWriterFactory();

    boolean exported = exporter.exportData(writerFactory, new ExportDetails("study_a"));

    assertFalse(exported);
  }

  @Test
  public void testExportDataThrowsIllegalStateExceptionWithMetadataStudyIdOnMismatch() {
    var exporter =
        exporterWith(
            Optional.of(metadata("study_a", "MUTATION_EXTENDED", "MAF")), Collections.emptyList());
    var writerFactory = new InMemoryFileWriterFactory();

    IllegalStateException exception =
        assertThrows(
            IllegalStateException.class,
            () -> exporter.exportData(writerFactory, new ExportDetails("study_b")));

    assertEquals(
        "Metadata study ID (study_a) does not match the provided study ID (study_b).",
        exception.getMessage());
  }

  @Test
  public void testExportDataThrowsIllegalStateExceptionWhenMetadataStudyIdIsNull() {
    var exporter =
        exporterWith(
            Optional.of(metadata(null, "MUTATION_EXTENDED", "MAF")), Collections.emptyList());
    var writerFactory = new InMemoryFileWriterFactory();

    IllegalStateException exception =
        assertThrows(
            IllegalStateException.class,
            () -> exporter.exportData(writerFactory, new ExportDetails("study_b")));

    assertEquals(
        "Metadata study ID (null) does not match the provided study ID (study_b).",
        exception.getMessage());
  }
}
