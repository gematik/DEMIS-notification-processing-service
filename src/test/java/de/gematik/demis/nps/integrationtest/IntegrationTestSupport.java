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

import static de.gematik.demis.nps.integrationtest.Stubs.FUTS;
import static de.gematik.demis.nps.integrationtest.Stubs.okJsonResource;
import static de.gematik.demis.nps.integrationtest.Stubs.setupStubForGetRequest;
import static de.gematik.demis.nps.test.DecryptionUtil.decryptData;
import static de.gematik.demis.nps.test.TestData.readResourceBytes;
import static de.gematik.demis.nps.test.TestUtil.getXmlParser;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.gematik.demis.nps.api.NotificationController;
import de.gematik.demis.nps.api.TestUserPropsValueResolver;
import de.gematik.demis.nps.base.data.CertificateDataEntity;
import de.gematik.demis.nps.base.data.CertificateRepository;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.hl7.fhir.r4.model.Binary;
import org.hl7.fhir.r4.model.Bundle;
import org.hl7.fhir.r4.model.Bundle.BundleEntryComponent;
import org.mockito.Mockito;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Helpers shared by the integration tests. */
final class IntegrationTestSupport {

  static final String NPS_ENDPOINT = "/$process-notification";
  static final String REQUEST_ID = "aaa-bbb-ccc";
  static final String USER_ID = "LABOR-12345";
  static final String DEFAULT_FHIR_PACKAGE_VERSIONS_VALUE = "disease:v6;laboratory:v6";

  private static final String CERTIFICATE_PATH_FORMAT = "/certificates/%s.der";

  private IntegrationTestSupport() {}

  /** Stubs the FUTS concept maps, which are the same for all tests. Call after WireMock reset. */
  static void stubFutsConceptMaps() {
    setupStubForGetRequest(
        FUTS,
        "/conceptmap/NotificationCategoryToTransmissionCategory",
        okJsonResource("futs-response-conceptmap-laboratory"));
    setupStubForGetRequest(
        FUTS,
        "/conceptmap/NotificationDiseaseCategoryToTransmissionCategory",
        okJsonResource("futs-response-conceptmap-disease"));
  }

  /** POST to the notification endpoint with the headers every request needs. */
  static MockHttpServletRequestBuilder notificationRequest(
      final String bodyAsJson, final boolean isTestNotification) {
    return post(NPS_ENDPOINT)
        .contentType(APPLICATION_JSON_VALUE)
        .content(bodyAsJson)
        .header(HttpHeaders.ACCEPT, APPLICATION_JSON_VALUE)
        .header("x-request-id", REQUEST_ID)
        .header(NotificationController.HEADER_SENDER, USER_ID)
        .header(TestUserPropsValueResolver.HEADER_IS_TEST_NOTIFICATION, isTestNotification);
  }

  /** Resets the repository mock and makes the certificates of the given offices available. */
  static void mockCertificates(
      final CertificateRepository certificateRepository, final List<String> healthOffices) {
    Mockito.reset(certificateRepository);
    final List<CertificateDataEntity> certificates =
        healthOffices.stream().map(IntegrationTestSupport::createCertEntity).toList();
    certificates.forEach(
        cert -> when(certificateRepository.findById(cert.id())).thenReturn(Optional.of(cert)));
    when(certificateRepository.findAll()).thenReturn(certificates);
  }

  static CertificateDataEntity createCertEntity(final String healthOffice) {
    return new CertificateDataEntity(
        healthOffice,
        readResourceBytes(CERTIFICATE_PATH_FORMAT.formatted(healthOffice)),
        LocalDateTime.now());
  }

  /** Decrypts the {@link Binary} of the given entry and parses the contained (XML) bundle. */
  static Bundle decryptBundle(final BundleEntryComponent encryptedEntry, final String healthOffice)
      throws Exception {
    final byte[] encryptedData = ((Binary) encryptedEntry.getResource()).getData();
    final String decrypted =
        new String(decryptData(healthOffice, encryptedData), StandardCharsets.UTF_8);
    return getXmlParser().parseResource(Bundle.class, decrypted);
  }
}
