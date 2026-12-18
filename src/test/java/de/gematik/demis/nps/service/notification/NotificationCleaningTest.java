package de.gematik.demis.nps.service.notification;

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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import de.gematik.demis.service.base.fhir.cleanup.ExtensionCleanupService;
import org.hl7.fhir.r4.model.Bundle;
import org.hl7.fhir.r4.model.Coding;
import org.hl7.fhir.r4.model.Composition;
import org.hl7.fhir.r4.model.Extension;
import org.hl7.fhir.r4.model.OperationOutcome;
import org.hl7.fhir.r4.model.Patient;
import org.hl7.fhir.r4.model.Resource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationCleaningTest {

  private static final String UNKNOWN_EXTENSION_URL = "http://example.org/unknown";
  private final OperationOutcome outcome = new OperationOutcome();
  @Mock private NotificationUpdateService updateService;
  @Mock private ExtensionCleanupService extensionCleanupService;
  @InjectMocks private NotificationCleaning cleaning;

  private static Bundle bundleWithTaggedResources() {
    final Bundle bundle = new Bundle();
    tag(bundle);
    final Patient patient = new Patient();
    tag(patient);
    final Composition composition = new Composition();
    tag(composition);
    bundle.addEntry().setResource(composition);
    bundle.addEntry().setResource(patient);
    return bundle;
  }

  private static Bundle bundleWithTaggedContainedPatient() {
    final Bundle bundle = new Bundle();
    final Patient patient = new Patient();
    final Patient contained = new Patient();
    contained.getMeta().addTag(new Coding("sys", "code", null));
    patient.addContained(contained);
    bundle.addEntry().setResource(patient);
    return bundle;
  }

  private static Resource containedOf(final Bundle bundle) {
    return ((Patient) bundle.getEntry().get(0).getResource()).getContained().get(0);
  }

  private static void tag(final Resource resource) {
    resource.getMeta().addTag(new Coding("sys", "code", null));
    resource.getMeta().addSecurity(new Coding("sys", "sec", null));
  }

  private static void assertNoTagsOrSecurity(final Bundle bundle) {
    assertThat(bundle.getMeta().getTag()).isEmpty();
    assertThat(bundle.getMeta().getSecurity()).isEmpty();
    bundle
        .getEntry()
        .forEach(
            e -> {
              assertThat(e.getResource().getMeta().getTag()).isEmpty();
              assertThat(e.getResource().getMeta().getSecurity()).isEmpty();
            });
  }

  @Nested
  class FeatureFlagEnabled {

    @BeforeEach
    void setUp() {
      cleaning.setFeatureFlagDeleteUnexpectedExtensionsEnabled(true);
    }

    @Test
    void shouldDelegateExtensionCleanup() {
      final Bundle bundle = bundleWithTaggedResources();

      cleaning.cleanNotification(bundle, outcome);

      verify(extensionCleanupService).cleanupUnexpectedExtensions(bundle, outcome);
    }

    @Test
    void shouldRemoveTagsAndSecurityFromBundleAndEntries() {
      final Bundle bundle = bundleWithTaggedResources();

      cleaning.cleanNotification(bundle, outcome);

      assertNoTagsOrSecurity(bundle);
      verify(updateService).updated(bundle, bundle);
    }

    @Test
    void shouldRemoveTagsFromContainedResources() {
      final Bundle bundle = bundleWithTaggedContainedPatient();
      final Resource contained = containedOf(bundle);

      cleaning.cleanNotification(bundle, outcome);

      assertThat(contained.getMeta().getTag()).isEmpty();
      verify(updateService).updated(bundle, contained);
    }

    @Test
    void shouldNotUpdateUntaggedBundle() {
      final Bundle bundle = new Bundle();
      bundle.addEntry().setResource(new Patient());

      cleaning.cleanNotification(bundle, outcome);

      verifyNoInteractions(updateService);
    }
  }

  @Nested
  class FeatureFlagDisabled {

    @BeforeEach
    void setUp() {
      cleaning.setFeatureFlagDeleteUnexpectedExtensionsEnabled(false);
    }

    @Test
    void shouldRemoveTagsAndSecurityFromBundleAndEntries() {
      final Bundle bundle = bundleWithTaggedResources();

      cleaning.cleanNotification(bundle, outcome);

      assertNoTagsOrSecurity(bundle);
      verify(updateService).updated(bundle, bundle);
    }

    @Test
    void shouldRemoveUnknownExtensionsWithLegacyLogic() {
      final Bundle bundle = bundleWithTaggedResources();
      final Patient patient = (Patient) bundle.getEntry().get(1).getResource();
      patient.addExtension(new Extension(UNKNOWN_EXTENSION_URL));

      cleaning.cleanNotification(bundle, outcome);

      assertThat(patient.getExtension()).isEmpty();
    }

    @Test
    void shouldNotDelegateExtensionCleanup() {
      cleaning.cleanNotification(bundleWithTaggedResources(), outcome);

      verifyNoInteractions(extensionCleanupService);
    }

    @Test
    void shouldRemoveTagsFromContainedResources() {
      final Bundle bundle = bundleWithTaggedContainedPatient();
      final Resource contained = containedOf(bundle);

      cleaning.cleanNotification(bundle, outcome);

      assertThat(contained.getMeta().getTag()).isEmpty();
      verify(updateService).updated(bundle, contained);
    }
  }
}
