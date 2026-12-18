package de.gematik.demis.nps.integrationtest;

/*-
 * #%L
 * notification-processing-service
 * %%
 * Copyright (C) 2025 - 2026 gematik GmbH
 * %%
 * Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the
 * European Commission – subsequent versions of the EUPL (the "Licence").
 * You may not use this work except in compliance with the Licence.
 *
 * You find a copy of the Licence in the "Licence" file or at
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the Licence is distributed on an "AS IS" basis,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either expressed or implied.
 * In case of changes by gematik find details in the "Readme" file.
 *
 * See the Licence for the specific language governing permissions and limitations under the Licence.
 *
 * *******
 *
 * For additional notes and disclaimer from gematik and in case of changes by gematik,
 * find details in the "Readme" file.
 * #L%
 */

import static com.github.tomakehurst.wiremock.client.WireMock.ok;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static de.gematik.demis.nps.config.NpsHeaders.HEADER_DEFAULT_FHIR_PACKAGE_VERSIONS;
import static de.gematik.demis.nps.integrationtest.IntegrationTestSupport.DEFAULT_FHIR_PACKAGE_VERSIONS_VALUE;
import static de.gematik.demis.nps.integrationtest.IntegrationTestSupport.decryptBundle;
import static de.gematik.demis.nps.integrationtest.IntegrationTestSupport.mockCertificates;
import static de.gematik.demis.nps.integrationtest.IntegrationTestSupport.notificationRequest;
import static de.gematik.demis.nps.integrationtest.IntegrationTestSupport.stubFutsConceptMaps;
import static de.gematik.demis.nps.integrationtest.Stubs.*;
import static de.gematik.demis.nps.test.DecryptionUtil.USER_1;
import static de.gematik.demis.nps.test.DecryptionUtil.USER_1_01_0_53;
import static de.gematik.demis.nps.test.DecryptionUtil.USER_TEST_INT;
import static de.gematik.demis.nps.test.TestData.readResourceAsString;
import static de.gematik.demis.nps.test.TestUtil.getJsonParser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import com.github.tomakehurst.wiremock.client.WireMock;
import de.gematik.demis.nps.base.data.CertificateRepository;
import java.util.List;
import org.hl7.fhir.instance.model.api.IBaseHasExtensions;
import org.hl7.fhir.r4.model.Bundle;
import org.hl7.fhir.r4.model.Bundle.BundleEntryComponent;
import org.hl7.fhir.r4.model.Extension;
import org.hl7.fhir.r4.model.OperationOutcome;
import org.hl7.fhir.r4.model.OperationOutcome.IssueSeverity;
import org.hl7.fhir.r4.model.OperationOutcome.IssueType;
import org.hl7.fhir.r4.model.OperationOutcome.OperationOutcomeIssueComponent;
import org.hl7.fhir.r4.model.Organization;
import org.hl7.fhir.r4.model.Parameters;
import org.hl7.fhir.r4.model.Parameters.ParametersParameterComponent;
import org.hl7.fhir.r4.model.Patient;
import org.hl7.fhir.r4.model.Reference;
import org.hl7.fhir.r4.model.Resource;
import org.hl7.fhir.r4.model.StringType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.UseMainMethod;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.wiremock.spring.EnableWireMock;

/**
 * Unexpected extensions reported by the validation service are removed from the notification before
 * it is processed further. The extensions are added to the laboratory example within the test
 * cases.
 */
@SpringBootTest(
    webEnvironment = WebEnvironment.RANDOM_PORT,
    useMainMethod = UseMainMethod.ALWAYS,
    properties = {
      "FEATURE_FLAG_DELETE_UNEXPECTED_EXTENSIONS_ENABLED=true",
      "FEATURE_FLAG_ERROR_ON_EXTENSION_PROCESSING_ENABLED=true",
      "nps.outcome-issue-threshold=warning"
    })
@EnableWireMock
@ActiveProfiles("integrationtest")
@AutoConfigureMockMvc
class UnexpectedExtensionIntegrationTest {

  private static final String INPUT = "/integrationtest/laboratory/input-notification.json";

  private static final String REMOVED_ORGANIZATION_URL =
      "https://example.org/unexpected-organization";
  private static final String KEPT_ORGANIZATION_URL = "https://example.org/allowed-organization";
  private static final String REMOVED_PRIMITIVE_URL = "https://example.org/unexpected-name";
  private static final String KEPT_PRIMITIVE_URL = "https://example.org/allowed-name";
  private static final String UNRESOLVABLE_LOCATION = "Bundle.entry[9999].resource.extension[0]";

  private static final String VALIDATION_MESSAGE_ID_SYSTEM =
      "http://hl7.org/fhir/java-core-messageId";
  private static final String UNEXPECTED_EXTENSION_MESSAGE_ID = "Unexpected_Extension";

  @Autowired MockMvc mockMvc;
  @MockitoBean CertificateRepository certificateRepository;

  private static Bundle loadInput() {
    return getJsonParser().parseResource(Bundle.class, readResourceAsString(INPUT));
  }

  private static int indexOfFirst(final Bundle bundle, final Class<? extends Resource> type) {
    final List<BundleEntryComponent> entries = bundle.getEntry();
    for (int i = 0; i < entries.size(); i++) {
      if (type.isInstance(entries.get(i).getResource())) {
        return i;
      }
    }
    throw new IllegalStateException("No entry of type " + type.getSimpleName());
  }

  private static Organization organization(final Bundle bundle, final int index) {
    return (Organization) bundle.getEntry().get(index).getResource();
  }

  private static void addExtensions(final IBaseHasExtensions element, final String... urls) {
    for (final String url : urls) {
      final var extension = element.addExtension();
      extension.setUrl(url);
      extension.setValue(new StringType("value"));
    }
  }

  /** Adds unexpected and allowed extensions and stubs the validation service to report them. */
  private static Bundle createBundleWithUnexpectedExtensionsAndStubValidation() {
    final Bundle bundle = loadInput();
    final int organizationIndex = indexOfFirst(bundle, Organization.class);
    final Organization organization = organization(bundle, organizationIndex);
    addExtensions(organization, REMOVED_ORGANIZATION_URL, KEPT_ORGANIZATION_URL);
    addExtensions(organization.getNameElement(), REMOVED_PRIMITIVE_URL, KEPT_PRIMITIVE_URL);
    stubValidationWithUnexpectedExtensions(
        "Bundle.entry[%d].resource.extension[0]".formatted(organizationIndex),
        "Bundle.entry[%d].resource.name.extension[0]".formatted(organizationIndex));
    return bundle;
  }

  private static void stubValidationWithUnexpectedExtensions(final String... locations) {
    final var issues = new StringBuilder();
    for (final String location : locations) {
      if (!issues.isEmpty()) {
        issues.append(',');
      }
      issues.append(
          """
          {"severity":"warning","code":"processing",
           "details":{"coding":[{"system":"%s","code":"%s"}]},
           "location":["%s"]}
          """
              .formatted(VALIDATION_MESSAGE_ID_SYSTEM, UNEXPECTED_EXTENSION_MESSAGE_ID, location));
    }
    setupStub(
        VS,
        WireMock.okJson(
            "{\"resourceType\":\"OperationOutcome\",\"issue\":[%s]}".formatted(issues)));
  }

  private static void assertRemovedExtensionsSummary(
      final OperationOutcome outcome, final int removedCount) {
    assertThat(outcome.getIssue())
        .extracting(
            OperationOutcomeIssueComponent::getSeverity,
            OperationOutcomeIssueComponent::getCode,
            OperationOutcomeIssueComponent::getDiagnostics)
        .containsOnlyOnce(
            tuple(
                IssueSeverity.WARNING,
                IssueType.INFORMATIONAL,
                "%d unerwartete Extension(s) wurden entfernt".formatted(removedCount)));
  }

  private static void assertRemovedResourceWarning(
      final OperationOutcome outcome, final String fullUrl, final int entryIndex) {
    assertThat(outcome.getIssue())
        .extracting(
            OperationOutcomeIssueComponent::getSeverity,
            OperationOutcomeIssueComponent::getCode,
            OperationOutcomeIssueComponent::getDiagnostics,
            issue -> issue.getLocation().stream().map(StringType::getValue).toList())
        .containsOnlyOnce(
            tuple(
                IssueSeverity.WARNING,
                IssueType.INFORMATIONAL,
                "Resource '%s' wurde aus dem Bundle entfernt, da sie nicht mehr referenziert wird."
                    .formatted(fullUrl),
                List.of("Bundle.entry[%d]".formatted(entryIndex))));
  }

  private static OperationOutcome extractOutcome(final MvcResult result) throws Exception {
    final Parameters parameters =
        getJsonParser().parseResource(Parameters.class, result.getResponse().getContentAsString());
    return parameters.getParameter().stream()
        .map(ParametersParameterComponent::getResource)
        .filter(OperationOutcome.class::isInstance)
        .map(OperationOutcome.class::cast)
        .findFirst()
        .orElseThrow();
  }

  private static void addOrganizationEntry(final Bundle bundle, final String url) {
    final Organization other = new Organization();
    other.setId(url.substring("urn:uuid:".length()));
    other.setName(url);
    bundle.addEntry().setFullUrl(url).setResource(other);
  }

  @BeforeEach
  void setup() {
    WireMock.reset();
    stubFutsConceptMaps();
    setupStub(LVS, ok());
    setupStub(DLS, ok());
    setupStub(NRS, okJsonResource("nrs-response-okay-laboratory"));
    setupStub(PS, okJsonResource("ps-response-okay"));
    setupStub(FSW, ok());
    setupStub(PDF, okByteResource("receipt-lab.pdf"));

    mockCertificates(certificateRepository, List.of(USER_1_01_0_53, USER_TEST_INT, USER_1));
  }

  private MvcResult process(final Bundle bundle) throws Exception {
    final String json = getJsonParser().encodeResourceToString(bundle);
    return mockMvc
        .perform(
            notificationRequest(json, false)
                .header(HEADER_DEFAULT_FHIR_PACKAGE_VERSIONS, DEFAULT_FHIR_PACKAGE_VERSIONS_VALUE))
        .andReturn();
  }

  /**
   * Processes the bundle successfully and returns both bundles contained in the transaction sent to
   * the FSW: the anonymized one and the decrypted health office one.
   */
  private StoredBundles processAndGetStoredBundles(final Bundle bundle) throws Exception {
    final MvcResult result = process(bundle);
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    final Bundle transaction = getJsonParser().parseResource(Bundle.class, getRequestBody(FSW));
    assertThat(transaction.getEntry()).hasSize(2);
    return new StoredBundles(
        (Bundle) transaction.getEntry().getFirst().getResource(),
        decryptBundle(transaction.getEntry().get(1), USER_1_01_0_53),
        extractOutcome(result));
  }

  @Test
  void shouldRemoveReportedUnexpectedExtensions() throws Exception {
    final var stored =
        processAndGetStoredBundles(createBundleWithUnexpectedExtensionsAndStubValidation());

    assertThat(stored.all())
        .hasSize(2)
        .allSatisfy(
            storedBundle ->
                assertThat(getJsonParser().encodeResourceToString(storedBundle))
                    .isNotEmpty()
                    .doesNotContain(REMOVED_ORGANIZATION_URL, REMOVED_PRIMITIVE_URL)
                    .contains(KEPT_ORGANIZATION_URL, KEPT_PRIMITIVE_URL));

    // one warning for each unexpected extension (validation outcome) and one for the removed
    // summary
    assertThat(stored.outcome().getIssue())
        .filteredOn(issue -> issue.getSeverity() == IssueSeverity.WARNING)
        .hasSize(2 + 1);
    assertRemovedExtensionsSummary(stored.outcome(), 2);
  }

  @Test
  void shouldRemoveResourcesOnlyReferencedByRemovedExtension() throws Exception {
    final String orphanUrl = "urn:uuid:11111111-1111-4111-8111-111111111111";
    final Bundle bundle = loadInput();
    final int organizationIndex = indexOfFirst(bundle, Organization.class);
    // the kept extension references an already existing resource
    final String keptUrl = bundle.getEntry().get(indexOfFirst(bundle, Patient.class)).getFullUrl();
    final int orphanIndex = bundle.getEntry().size();
    addOrganizationEntry(bundle, orphanUrl);
    // the orphan is removed together with the extension
    final Organization organization = organization(bundle, organizationIndex);
    organization.addExtension(new Extension(REMOVED_ORGANIZATION_URL, new Reference(orphanUrl)));
    organization.addExtension(new Extension(KEPT_ORGANIZATION_URL, new Reference(keptUrl)));
    stubValidationWithUnexpectedExtensions(
        "Bundle.entry[%d].resource.extension[0]".formatted(organizationIndex));

    final int bundleEntrySize = bundle.getEntry().size();

    final var stored = processAndGetStoredBundles(bundle);

    assertThat(stored.all())
        .hasSize(2)
        .allSatisfy(
            storedBundle -> {
              assertThat(getJsonParser().encodeResourceToString(storedBundle))
                  .isNotEmpty()
                  .doesNotContain(REMOVED_ORGANIZATION_URL, orphanUrl)
                  .contains(KEPT_ORGANIZATION_URL, keptUrl);
              assertThat(storedBundle.getEntry()).hasSize(bundleEntrySize - 1);
            });

    // one warning for the removed extension (validation), one for the removed resource and one
    // summary warning about the removed extensions
    assertThat(stored.outcome().getIssue())
        .filteredOn(issue -> issue.getSeverity() == IssueSeverity.WARNING)
        .hasSize(3);
    assertRemovedExtensionsSummary(stored.outcome(), 1);
    assertRemovedResourceWarning(stored.outcome(), orphanUrl, orphanIndex);
  }

  @Test
  void shouldReturnUnprocessableContentForUnresolvableLocation() throws Exception {
    stubValidationWithUnexpectedExtensions(UNRESOLVABLE_LOCATION);

    final MvcResult result = process(loadInput());

    assertThat(result.getResponse().getStatus()).isEqualTo(422);
    assertThat(result.getResponse().getContentAsString()).contains("EXTENSION_CLEANUP_FAILED");
    WireMock.verify(0, postRequestedFor(FSW));
  }

  private record StoredBundles(Bundle anonymized, Bundle healthOffice, OperationOutcome outcome) {
    List<Bundle> all() {
      return List.of(anonymized, healthOffice);
    }
  }

  @Nested
  @TestPropertySource(properties = "FEATURE_FLAG_DELETE_UNEXPECTED_EXTENSIONS_ENABLED=false")
  class DeleteUnexpectedExtensionsDisabled {

    @Test
    void shouldRemoveExtensionsThatAreNotWhitelisted() throws Exception {
      final var stored =
          processAndGetStoredBundles(createBundleWithUnexpectedExtensionsAndStubValidation());

      // legacy logic deletes all not whitelisted extensions independent of validation output
      assertThat(stored.all())
          .hasSize(2)
          .allSatisfy(
              storedBundle ->
                  assertThat(getJsonParser().encodeResourceToString(storedBundle))
                      .isNotEmpty()
                      .doesNotContain(
                          REMOVED_ORGANIZATION_URL,
                          KEPT_ORGANIZATION_URL,
                          REMOVED_PRIMITIVE_URL,
                          KEPT_PRIMITIVE_URL));
      assertThat(stored.outcome().getIssue())
          .extracting(OperationOutcomeIssueComponent::getDiagnostics)
          .noneMatch(diagnostics -> diagnostics != null && diagnostics.contains("wurden entfernt"));
    }
  }

  @Nested
  @TestPropertySource(properties = "FEATURE_FLAG_ERROR_ON_EXTENSION_PROCESSING_ENABLED=false")
  class CleanupFailOnErrorDisabled {

    @Test
    void shouldIgnoreUnresolvableLocationAndContinueProcessing() throws Exception {
      stubValidationWithUnexpectedExtensions(UNRESOLVABLE_LOCATION);

      final var stored = processAndGetStoredBundles(loadInput());

      assertThat(stored.healthOffice().getEntry()).hasSize(loadInput().getEntry().size());
    }
  }
}
