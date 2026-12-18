f<div style="text-align:right"><img src="media/Gematik_Logo_Flag_small.png" alt="gematik GmbH Logo"/> <br/> </div>

# Notification-Processing-Service Release Notes

## Release 2.17.0
- updated spring-parent to 4.1.19
- removed unexpected extensions from bundles (if `FEATURE_FLAG_DELETE_UNEXPECTED_EXTENSIONS_ENABLED` is true)
  - resources left orphaned by the removal are removed as well
  - on error, processing is aborted with HTTP 422 (if `FEATURE_FLAG_ERROR_ON_EXTENSION_PROCESSING_ENABLED` is true)

## Release 2.16.0
- Updated minor/patch versions of dependencies
- updated spring-parent to 4.1.19
- updated docker base image to gematik1/osadl-alpine-openjdk25-jre:1.1.4
- activated AOT cache for improved start up times
- removed FEATURE_FLAG_FEIGN_INTERCEPTOR_ENABLED

## Release 2.15.2
- added more detailed text for null message after validation failed (e.g. email)

## Release 2.15.1
- updated spring-parent to 4.1.11
- added header x-sender for header forwarding
- updated docker base image to gematik1/osadl-alpine-openjdk25-jre:1.0.7
- added vex documents to repository

## Release 2.15.0
- moved receipt generation to notification builder library
- added FF FEATURE_FLAG_RECEIPT_WITH_NBL
- removed FEATURE_FLAG_NEW_ERROR_MESSAGE_FOR_FAILED_ROUTING

## Release 2.14.0
- set x-fhir-package-version header if not provided in incoming request
- arranged jvm options and resource limits
- removed FEATURE_FLAG_NBL_FOR_NOTBYNAME_ENABLED
- hardened §7.3 gate keeping
- fixed handling of falsy custom environment variables (false, 0) in helm chart
- removed FEATUR_FLAG_FHIR_CORE_SPLIT

## Release 2.13.0
- upgraded to spring boot 4 
- updated spring-parent to 4.0.5
- added FEATURE_FLAG_FILTER_INVALID_XML_CODEPOINTS
- added pre-encryption filtering of invalid XML code points

## Release 2.12.2
- arranged jvm options and resource limits
- optimized custom environment variables handling in helm chart
- updated docker base image to gematik1/osadl-alpine-openjdk25-jre:1.0.5
- replaced ff FEATURE_FLAG_RELAXED_VALIDATION by x-validation-relaxed request header control
- harmonized error handling of type resolver and pre-check with validation-service behavior.

## Release 2.12.1
- added debug-logs
- updated notification-builder-library to version 9.2.7

## Release 2.12.0
- removed FEATURE_FLAG_FOLLOW_UP_NOTIFICATION
- updated TransmittingSiteSearchText.xml
- updated spring-parent to version 2.16.1
- updated base image to gematik1/osadl-alpine-openjdk25-jre:1.0.4

## Release 2.11.1
- updated spring parent to 2.15.8

## Release 2.11.0
- added CONF_FLAG_LOGGING_RELAXED_VALIDATION to log sender IDs of users relying on relaxed validation
- updated notification builder library to 9.2.2
- added handling of UnprocessableEntityException for unresolvable references in bundles during excerpt creation

## Release 2.10.0
- Removed istio helm chart
- updated base-image and updated from java 21 to java 25
- made header forwarding fit for split of fhir core package
- removed FEATURE_FLAG_CODEMAPPING_SERVICE_BASE
- changed exception message for non-routable notifications
- added FEATURE_FLAG_NEW_ERROR_MESSAGE_FOR_FAILED_ROUTING
- reduced FEATURE_FLAG_NOTIFICATIONS_7_3 use to only check incoming notifications but not for processing intermediate steps
- refactored pdf generation to always use pre encrypted bundles
- bumped spring parent to 2.15.5

## Release 2.9.1
- removed feature flag FEATURE_FLAG_NEW_API_ENDPOINTS
- optimized logging for notification processing steps

## Release 2.9.0
- removed high cardinality metrics
- added endpoint metrics counters including api version, submission type and request origin
- added logging for processing outcome for successful and failed notifications
- added anonymous excerpt creation for 7.3 notifications through notification builder library
- added use of service base client for code mapping connection
- added new feature flag FEATURE_FLAG_CODEMAPPING_SERVICE_BASE
- updated spring parent to 2.14.19
- removed feature flag FEATURE_FLAG_TUBERCULOSIS_ROUTING_ENABLED

## Release 2.8.0
- bumped spring parent to 2.14.10
- added test user tag handling to new excerpt creation
- increased standard memory resources to 1Gi in helm chart

## Release 2.7.3
- add new excerpt creation through notification builder library.
- bump spring parent to 2.14.7
- add feature flag FEATURE_FLAG_NBL_FOR_NOTBYNAME_ENABLED
- corrected release notes

## Release 2.7.2
- remove feature flag FEATURE_FLAG_LV_DISEASE
- add http://fhir.de/StructureDefinition/gender-amtlich-de to whitelist for notification cleaning

## Release 2.7.2
- remove feature flag FEATURE_FLAG_LV_DISEASE
- add http://fhir.de/StructureDefinition/gender-amtlich-de to whitelist for notification cleaning

## Release 2.7.1
- bump spring parent to 2.14.2
- add additional info to error message for a validation error in lvs processing
- error id in operation-outcome moved from location to diagnostics (FEATURE_FLAG_MOVE_ERROR_ID_TO_DIAGNOSTICS)
- add validation of notificationId to be UUID, before sending request to store notification to DLS, skip storing if invalid

## Release 2.7.0
- bump spring parent to 2.13.4
- remove FEATURE_FLAG_TEST_ROUTING_V2
- introduce FEATURE_FLAG_FOLLOW_UP_NOTIFICATIONS and respective structures to
  update DLS

## Release 2.6.1
- Adding extra header for requests to FUTS new APIs
- forward x-sender header to validation service
- add option to verify principal has required roles to send notification
- add option to write a custodian to a receipt bundle for test notifications
- Bump spring-parent to 2.12.13

## Release 2.6.0
- add API_ENTRYPOINT configuration for new api endpoints

## Release 2.5.0
- add feature flag FEATURE_FLAG_NEW_API_ENDPOINTS for header propagation of x-fhir-api-version and x-fhir-profile to
  validation-service

## Release 2.4.3
- fix issue with §7.4 notification and pdf creation

## Release 2.4.2
- update Spring-Parent with new Notification-Builder-Library
- add default feature flags FEATURE_FLAG_NOTIFICATION_PRE_CHECK, FEATURE_FLAG_LV_DISEASE to values.yaml
- handle 422 from NRS

## Release 2.4.1
- add support for new NRS Action

## Release 2.4.0
- Remove Feature Flag for 7.4
- Removal of deprecated NRS client
- Removal of deprecated Pseudo-Storage Service (PSS) client
- additional §7.3 handling
- update spring parent
- remove all NCAPI references

## Release 2.3.2
- Remove Feature Flag for 7.4
- Removal of deprecated NRS client

## Release 2.3.1
- fixed relaxed validation feature flag naming

## Release 2.3.0
- Renamed feature flag for relaxed validation to `feature.flag.relaxed_validation` and disabled by default
- Updated dependencies

## Release 2.2.0
- Introduced Feature Flag to disable the communication with the Pseudonymization Storage Service (PSS)
- uses lenient parser when relaxed validation was used to send data to NRS

## Release 2.1.1
- change base chart to istio hostnames
- updating dependencies

## Release 2.1.0
- lift test user configuration up to controller
- prepare new test user configuration mechanism based on HTTP headers
- setting new resources in helm chart
- setting new timeouts and retries in helm chart

## Release 2.0.1
- disable bundle validation for test notifications and rki recipient
- allow multiple notifications for one recipient
- Updated ospo-resources for adding additional notes and disclaimer

## Release 2.0.0
- Add service API documentation
- Update §7.4 bundles

## Release 1.5.0
- Enabling of §7.3 notifications
- updated further health department contact data

## Release 1.4.0

### Release changed

- First official GitHub-Release
- Connecting NPS and Certificate-Update-Service (CUS)
- Activation of Context-Enrichment-Service
- Enabling of §7.4 notifications
- Dependency-Updates (CVEs et al.)
- Update Base-Image to OSADL

## Release 1.1.0

### Release changed

- Removed feature flag for communicating with FUTS to retrieve ConceptMaps
- The Retrieval of ConceptMaps is now always done by contacting FUTS

## Release 1.0.5

### Release fixed

- CVEs

## Release 1.0.4

### Release added

- Feature flag for communicating with FUTS to retrieve ConceptMaps
- Feature flag for communicating with Lifecycle Validation Service

### Release fixed

- CVEs

## Release 1.0.3

### Release fixed

- CVEs

## Release 1.0.2

### Release fixed

- CVEs

## Release 1.0.1

### Release fixed

- CVEs

## Release 1.0.0

Initial Release
