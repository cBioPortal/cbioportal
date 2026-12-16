package org.cbioportal.infrastructure.repository.clickhouse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/**
 * Statically validates every ClickHouse MyBatis XML mapper in {@code
 * src/main/resources/mappers/clickhouse/}.
 *
 * <p>In accordance with AGENTS.md, a query that reads study-specific data must constrain the study
 * column to the list the caller supplied, because {@code @PreAuthorize} only checks the studies
 * named in the request and cannot check what the query then reads.
 *
 * <p>Every statement is found by parsing the XML (not by regex), so attribute order and extra
 * attributes such as {@code resultType} cannot hide a statement. Each statement's SQL is expanded
 * through its {@code <include>}s and must contain a <em>scoping predicate</em>: a study column
 * compared with a bound value, for example {@code cs.cancer_study_identifier IN <foreach ...>} or
 * {@code cancer_study_id = #{studyId}}. Merely naming a study column in the projection, a join or
 * an {@code ORDER BY} does not count. A statement without such a predicate must be listed in {@link
 * #AUDITED_EXCEPTIONS} with a justification.
 *
 * <p>This is still a textual check. It proves a bound predicate is present, not that it is the
 * caller's study list, and it is not sensitive to which {@code <if>} branch contains it.
 */
public class AllClickhouseMappersStudyFilterArchTest {

  private static final Path MAPPERS_ROOT = Path.of("src/main/resources/mappers/clickhouse");

  private static final List<String> STATEMENT_TAGS =
      List.of("select", "insert", "update", "delete");

  private static final int MAX_INCLUDE_DEPTH = 10;

  private static final String STUDY_COLUMN =
      "(?:\\w+\\.)?(?:cancer_study_identifier|cancer_study_id|study_id)";

  /** A bound parameter or a {@code <foreach>} over a bound collection. */
  private static final String BOUND_VALUE = "(?:<foreach\\b|#\\{)";

  /** {@code <study column> IN (<foreach|#{ ...} or <study column> = #{...}}. */
  private static final Pattern SCOPING_PREDICATE =
      Pattern.compile(
          STUDY_COLUMN + "\\s*(?:IN\\s*\\(?\\s*" + BOUND_VALUE + "|=\\s*#\\{)",
          Pattern.CASE_INSENSITIVE);

  /** {@code (<study column>, <other column>) IN <foreach ...>}. */
  private static final Pattern TUPLE_SCOPING_PREDICATE =
      Pattern.compile(
          "\\(\\s*" + STUDY_COLUMN + "\\s*,\\s*[\\w.]+\\s*\\)\\s+IN\\s*\\(?\\s*" + BOUND_VALUE,
          Pattern.CASE_INSENSITIVE);

  /**
   * Statements that are legitimately exempt from a direct study predicate. Each one must say who
   * guarantees the scoping instead. Format: {@code "<mapper file name>.<statement id>"}.
   *
   * <p>Entries that actually carry a scoping predicate, or that no longer exist, fail the build, so
   * this list cannot go stale.
   */
  private static final Set<String> AUDITED_EXCEPTIONS =
      Set.of(
          // ---- Reference data, not study-specific ----
          "ClickhouseAlterationMapper.getGenePanelGenes",
          "ClickhouseAlterationMapper.getEntityToGenePanels",
          "ClickhouseMutationDataMapper.getGenePanelGenes",

          // ---- Scoped by sample/patient identifiers the request was already authorized for ----
          "ClickhouseAlterationMapper.getAlterationCountByGeneGivenSamplesAndMolecularProfiles",
          "ClickhouseAlterationMapper.getAlterationCountByGeneGivenPatientsAndMolecularProfiles",
          "ClickhouseClinicalDataMapper.getClinicalDataCountsForEnrichments",
          "ClickhouseClinicalDataMapper.fetchClinicalDataSummaryForEnrichments",

          // ---- Scoped by molecular profile / entity stable ids the request was authorized for
          // ----
          "GenericAssayMapper.getGenericAssayProfiles",
          "GenericAssayMapper.getGenericAssayStableIdsByProfileIds",
          "GenericAssayMapper.getGenericAssayMetaByStableIds",
          "GenericAssayMapper.countGenericAssayMetaByStableIds",
          "GenericAssayMapper.getGenericAssayMetaByProfileIds",
          "GenericAssayMapper.countGenericAssayMetaByProfileIds",
          "ClickhouseMutationDataMapper.getMutationsInMultipleMolecularProfilesId",
          "ClickhouseMutationDataMapper.getSummaryMutationsInMultipleMolecularProfiles",
          "ClickhouseMutationDataMapper.getDetailedMutationsInMultipleMolecularProfiles",
          "ClickhouseMutationDataMapper.getMetaMutationsInMultipleMolecularProfiles",

          // ---- Scoped by pre-authorized sample list stable ids ----
          "ClickhouseSampleMapper.getSamplesBySampleListIds",
          "ClickhouseSampleMapper.getSummarySamplesBySampleListIds",
          "ClickhouseSampleMapper.getDetailedSamplesBySampleListIds",
          "ClickhouseSampleMapper.getMetaSamplesBySampleListIds",

          // ---- Intentionally unscoped "all studies" queries; the caller filters or only uses the
          // result as an internal lookup ----
          // Counts are attached to studies after which GetCancerStudyMetadataUseCase.execute()
          // applies @PostFilter, and getStudy() keeps only the requested study (@PreAuthorize).
          "CancerStudyMapper.getResourceCountsForAllStudies",
          // Cached attrId -> datatype lookup used by binning; never returned to a client.
          "ClickhouseClinicalAttributesMapper.getClinicalAttributes",
          // Cached stableId -> study lookup for profile ids the request already named.
          "ClickhouseAlterationMapper.getAllMolecularProfiles");

  /** A parsed mapper file: its file name (used in exception keys), namespace and document. */
  record Mapper(String name, String namespace, Document document) {}

  // ---------------------------------------------------------------------------------------------
  // Tests against the real mappers
  // ---------------------------------------------------------------------------------------------

  @Test
  public void allClickHouseMappersAreWellFormedXml() throws Exception {
    // Parsing happens in loadMappers(); a malformed file fails there.
    assertThat(loadMappers()).as("ClickHouse mapper XML files").isNotEmpty();
  }

  @Test
  public void everyClickHouseStatementEnforcesStudyScopingOrIsAudited() throws Exception {
    List<Mapper> mappers = loadMappers();

    assertThat(statementKeys(mappers)).as("statements found in the mappers").isNotEmpty();
    assertThat(findUnscoped(mappers, AUDITED_EXCEPTIONS))
        .as(
            "Statements with no study scoping predicate (a study column compared to a bound value)."
                + " Add the predicate, or add the statement to AUDITED_EXCEPTIONS in"
                + " AllClickhouseMappersStudyFilterArchTest with a justification.")
        .isEmpty();
  }

  @Test
  public void auditedExceptionsAreNotStaleAndReallyLackAScopingPredicate() throws Exception {
    List<Mapper> mappers = loadMappers();

    assertThat(statementKeys(mappers))
        .as("every AUDITED_EXCEPTIONS entry must name an existing statement")
        .containsAll(AUDITED_EXCEPTIONS);

    Set<String> unscoped = new LinkedHashSet<>(findUnscoped(mappers, Set.of()));
    assertThat(unscoped)
        .as("exceptions that now carry a scoping predicate should be removed from the list")
        .containsAll(AUDITED_EXCEPTIONS);
  }

  /** The regression from review: deleting the whole {@code <where>} must be noticed. */
  @Test
  public void removingTheWhereBlockFromARealSelectIsDetected() throws Exception {
    Path file = MAPPERS_ROOT.resolve("clinical_attributes/ClickhouseClinicalAttributesMapper.xml");
    String key = "ClickhouseClinicalAttributesMapper.getClinicalAttributesForStudies";

    assertThat(findUnscoped(List.of(parseMapper(file)), Set.of()))
        .as("the select is scoped as committed")
        .doesNotContain(key);

    Mapper mapper = parseMapper(file);
    Element select = statement(mapper, "getClinicalAttributesForStudies");
    NodeList wheres = select.getElementsByTagName("where");
    assertThat(wheres.getLength()).as("<where> blocks in the select").isPositive();
    while (wheres.getLength() > 0) {
      Node where = wheres.item(0);
      where.getParentNode().removeChild(where);
    }

    assertThat(findUnscoped(List.of(mapper), Set.of()))
        .as("projection and join still name the study columns, but nothing restricts them")
        .contains(key);
  }

  // ---------------------------------------------------------------------------------------------
  // Tests of the checker itself, on synthetic mappers
  // ---------------------------------------------------------------------------------------------

  @Test
  public void selectWhoseIdIsNotTheFirstAttributeIsStillChecked() throws Exception {
    Mapper mapper =
        mapperOf(
            "<select resultType=\"int\" id=\"unfiltered\">SELECT count(*) FROM"
                + " sample_derived</select>");

    assertThat(findUnscoped(List.of(mapper), Set.of())).containsExactly("Test.unfiltered");
  }

  @Test
  public void aStudyColumnInTheProjectionOrJoinDoesNotCount() throws Exception {
    Mapper mapper =
        mapperOf(
            "<select id=\"leaky\">SELECT s.cancer_study_identifier AS studyId FROM sample s "
                + "JOIN cancer_study cs ON s.cancer_study_id = cs.cancer_study_id "
                + "ORDER BY cs.cancer_study_identifier</select>");

    assertThat(findUnscoped(List.of(mapper), Set.of())).containsExactly("Test.leaky");
  }

  @Test
  public void aStudyColumnComparedToASubqueryOrLiteralDoesNotCount() throws Exception {
    Mapper mapper =
        mapperOf(
            "<select id=\"subquery\">SELECT 1 FROM sample WHERE cancer_study_identifier IN "
                + "(SELECT cancer_study_identifier FROM cancer_study)</select>"
                + "<select id=\"literal\">SELECT 1 FROM sample WHERE cancer_study_id = 1</select>");

    assertThat(findUnscoped(List.of(mapper), Set.of()))
        .containsExactlyInAnyOrder("Test.subquery", "Test.literal");
  }

  @Test
  public void aMentionInAXmlCommentDoesNotCount() throws Exception {
    Mapper mapper =
        mapperOf(
            "<select id=\"commented\">SELECT 1 FROM sample "
                + "<!-- WHERE cancer_study_identifier IN (#{studyId}) -->"
                + "</select>");

    assertThat(findUnscoped(List.of(mapper), Set.of())).containsExactly("Test.commented");
  }

  @Test
  public void boundPredicatesPass() throws Exception {
    Mapper mapper =
        mapperOf(
            "<select id=\"inList\">SELECT 1 FROM sample <where> cancer_study_identifier IN <foreach"
                + " item=\"s\" collection=\"studyIds\" open=\"(\" separator=\",\" close=\")\">"
                + "#{s}</foreach></where></select><select id=\"equals\">SELECT 1 FROM sample WHERE"
                + " cancer_study_id = #{studyId}</select><select id=\"tuple\">SELECT 1 FROM sample"
                + " WHERE (cancer_study_id, stable_id) IN <foreach item=\"s\" collection=\"ids\""
                + " open=\"(\" separator=\",\" close=\")\">(#{s.a}, #{s.b})</foreach></select>");

    assertThat(findUnscoped(List.of(mapper), Set.of())).isEmpty();
  }

  @Test
  public void aPredicateInAnIncludedFragmentCounts() throws Exception {
    Mapper mapper =
        mapperOf(
            "<sql id=\"byStudy\">WHERE cancer_study_identifier IN <foreach item=\"s\""
                + " collection=\"studyIds\" open=\"(\" separator=\",\" close=\")\">"
                + "#{s}</foreach></sql><sql id=\"noPredicate\">WHERE 1 = 1</sql><select"
                + " id=\"viaFragment\">SELECT 1 FROM sample <include"
                + " refid=\"byStudy\"/></select><select id=\"viaWeakFragment\">SELECT 1 FROM sample"
                + " <include refid=\"noPredicate\"/></select>");

    assertThat(findUnscoped(List.of(mapper), Set.of())).containsExactly("Test.viaWeakFragment");
  }

  @Test
  public void aQualifiedIncludeResolvesInAnotherMapper() throws Exception {
    Mapper other =
        parseMapper(
            "Other",
            "<mapper namespace=\"t.Other\"><sql id=\"byStudy\">WHERE cancer_study_id = #{studyId}"
                + "</sql></mapper>");
    Mapper mapper =
        mapperOf(
            "<select id=\"cross\">SELECT 1 FROM x <include refid=\"t.Other.byStudy\"/></select>");

    assertThat(findUnscoped(List.of(mapper, other), Set.of())).isEmpty();
  }

  @Test
  public void anUnresolvedIncludeFailsInsteadOfBeingTreatedAsEmpty() throws Exception {
    Mapper mapper =
        mapperOf("<select id=\"broken\">SELECT 1 FROM x <include refid=\"missing\"/></select>");

    assertThatThrownBy(() -> findUnscoped(List.of(mapper), Set.of()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("missing");
  }

  @Test
  public void aStatementWithoutAnIdFails() throws Exception {
    Mapper mapper = mapperOf("<select resultType=\"int\">SELECT 1</select>");

    assertThatThrownBy(() -> findUnscoped(List.of(mapper), Set.of()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("id");
  }

  @Test
  public void writeStatementsAreCheckedToo() throws Exception {
    Mapper mapper = mapperOf("<delete id=\"wipe\">DELETE FROM sample</delete>");

    assertThat(findUnscoped(List.of(mapper), Set.of())).containsExactly("Test.wipe");
  }

  @Test
  public void auditedExceptionsAreSkipped() throws Exception {
    Mapper mapper = mapperOf("<select id=\"reference\">SELECT * FROM gene</select>");

    assertThat(findUnscoped(List.of(mapper), Set.of("Test.reference"))).isEmpty();
  }

  // ---------------------------------------------------------------------------------------------
  // The checker
  // ---------------------------------------------------------------------------------------------

  /**
   * Keys ({@code "<mapper name>.<id>"}) of every statement that has no scoping predicate and is not
   * in {@code auditedExceptions}.
   */
  static List<String> findUnscoped(List<Mapper> mappers, Set<String> auditedExceptions) {
    Map<String, Element> fragments = collectFragments(mappers);
    List<String> unscoped = new ArrayList<>();
    for (Mapper mapper : mappers) {
      for (Element statement : statements(mapper)) {
        String key = mapper.name() + "." + statement.getAttribute("id");
        if (auditedExceptions.contains(key)) {
          continue;
        }
        String sql = expand(statement, mapper, fragments, key, 0).replaceAll("\\s+", " ");
        if (!SCOPING_PREDICATE.matcher(sql).find()
            && !TUPLE_SCOPING_PREDICATE.matcher(sql).find()) {
          unscoped.add(key);
        }
      }
    }
    return unscoped;
  }

  static Set<String> statementKeys(List<Mapper> mappers) {
    Set<String> keys = new LinkedHashSet<>();
    for (Mapper mapper : mappers) {
      for (Element statement : statements(mapper)) {
        String key = mapper.name() + "." + statement.getAttribute("id");
        assertThat(keys.add(key)).as("duplicate statement %s", key).isTrue();
      }
    }
    return keys;
  }

  /**
   * Every statement element of a mapper, found from the parsed document so that attribute order
   * cannot hide one. A statement-named element that is not a direct child of {@code <mapper>}, or
   * one without an {@code id}, is an error rather than silently skipped.
   */
  static List<Element> statements(Mapper mapper) {
    Element root = mapper.document().getDocumentElement();
    List<Element> statements = new ArrayList<>();
    for (Node child = root.getFirstChild(); child != null; child = child.getNextSibling()) {
      if (child instanceof Element element && STATEMENT_TAGS.contains(element.getTagName())) {
        if (element.getAttribute("id").isBlank()) {
          throw new IllegalStateException(
              "A <" + element.getTagName() + "> in " + mapper.name() + " has no id");
        }
        statements.add(element);
      }
    }
    for (String tag : STATEMENT_TAGS) {
      long declared = root.getElementsByTagName(tag).getLength();
      long direct = statements.stream().filter(e -> e.getTagName().equals(tag)).count();
      if (declared != direct) {
        throw new IllegalStateException(
            mapper.name()
                + " declares "
                + declared
                + " <"
                + tag
                + "> elements but only "
                + direct
                + " are direct children of <mapper>; every statement must be checked");
      }
    }
    return statements;
  }

  private static Map<String, Element> collectFragments(List<Mapper> mappers) {
    Map<String, Element> fragments = new HashMap<>();
    for (Mapper mapper : mappers) {
      Element root = mapper.document().getDocumentElement();
      for (Node child = root.getFirstChild(); child != null; child = child.getNextSibling()) {
        if (child instanceof Element element && element.getTagName().equals("sql")) {
          fragments.put(mapper.namespace() + "." + element.getAttribute("id"), element);
        }
      }
    }
    return fragments;
  }

  /**
   * The statement's SQL with every {@code <include>} replaced by the fragment it names. Comments
   * are dropped; other elements ({@code <where>}, {@code <if>}, {@code <foreach>} ...) are kept as
   * markers so a bound {@code <foreach>} can be recognised. Like MyBatis, an unqualified {@code
   * refid} resolves against the namespace of the statement being built.
   */
  private static String expand(
      Node node, Mapper mapper, Map<String, Element> fragments, String key, int depth) {
    if (depth > MAX_INCLUDE_DEPTH) {
      throw new IllegalStateException("<include> nesting too deep (cycle?) in " + key);
    }
    StringBuilder sql = new StringBuilder();
    for (Node child = node.getFirstChild(); child != null; child = child.getNextSibling()) {
      switch (child.getNodeType()) {
        case Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> sql.append(child.getNodeValue());
        case Node.ELEMENT_NODE -> {
          Element element = (Element) child;
          if (element.getTagName().equals("include")) {
            String refid = element.getAttribute("refid");
            String qualified = refid.contains(".") ? refid : mapper.namespace() + "." + refid;
            Element fragment = fragments.get(qualified);
            if (fragment == null) {
              throw new IllegalStateException(
                  "Unresolved <include refid=\"" + refid + "\"> in " + key);
            }
            sql.append(' ').append(expand(fragment, mapper, fragments, key, depth + 1)).append(' ');
          } else {
            sql.append(" <").append(element.getTagName());
            NamedNodeMap attributes = element.getAttributes();
            for (int i = 0; i < attributes.getLength(); i++) {
              sql.append(' ')
                  .append(attributes.item(i).getNodeName())
                  .append('=')
                  .append(attributes.item(i).getNodeValue());
            }
            sql.append("> ")
                .append(expand(element, mapper, fragments, key, depth))
                .append(" </")
                .append(element.getTagName())
                .append("> ");
          }
        }
        default -> {
          // comments and processing instructions carry no SQL
        }
      }
    }
    return sql.toString();
  }

  // ---------------------------------------------------------------------------------------------
  // Loading
  // ---------------------------------------------------------------------------------------------

  private static Element statement(Mapper mapper, String id) {
    return statements(mapper).stream()
        .filter(e -> e.getAttribute("id").equals(id))
        .findFirst()
        .orElseThrow(
            () -> new IllegalStateException("No statement " + id + " in " + mapper.name()));
  }

  private static Mapper mapperOf(String statements) throws Exception {
    return parseMapper("Test", "<mapper namespace=\"t.Test\">" + statements + "</mapper>");
  }

  private static List<Mapper> loadMappers() throws Exception {
    List<Path> files;
    try (Stream<Path> stream = Files.walk(MAPPERS_ROOT)) {
      files =
          stream
              .filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".xml"))
              .sorted()
              .toList();
    }
    Map<String, Mapper> mappers = new LinkedHashMap<>();
    for (Path file : files) {
      Mapper mapper = parseMapper(file);
      assertThat(mappers.put(mapper.name(), mapper))
          .as("duplicate mapper file name %s", file)
          .isNull();
    }
    return List.copyOf(mappers.values());
  }

  private static Mapper parseMapper(Path file) throws Exception {
    String name = file.getFileName().toString().replaceFirst("\\.xml$", "");
    return parseMapper(name, Files.readString(file, StandardCharsets.UTF_8));
  }

  private static Mapper parseMapper(String name, String xml) throws Exception {
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setValidating(false);
    // The DTD in the doctype would otherwise be fetched over the network.
    factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
    Document document = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
    String namespace = document.getDocumentElement().getAttribute("namespace");
    return new Mapper(name, namespace, document);
  }
}
