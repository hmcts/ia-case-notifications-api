package uk.gov.hmcts.reform.iacasenotificationsapi.domain.personalisation.homeoffice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.*;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.personalisation.utils.SubjectPrefixesInitializer.initializePrefixesDetained;

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCase;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.field.YesOrNo;
import uk.gov.hmcts.reform.iacasenotificationsapi.infrastructure.CustomerServicesProvider;
import uk.gov.hmcts.reform.iacasenotificationsapi.infrastructure.EmailAddressFinder;

@ExtendWith(MockitoExtension.class)
class HomeOfficeUpdateFtpaDecisionPersonalisationTest {

    private final String subjectPrefix = "Immigration and Asylum appeal";
    private final Long caseId = 12345L;
    private final String templateId = "someTemplateId";
    private final String iaExUiFrontendUrl = "http://localhost";
    private final String appealReferenceNumber = "PA/12345/2026";
    private final String homeOfficeReferenceNumber = "A1234567";
    private final String appellantGivenNames = "Talha";
    private final String appellantFamilyName = "Awan";
    private final String homeOfficeEmail = "ho-ftpa@example.com";
    private final Map<String, String> customerServices = ImmutableMap.of(
        "customerServicesTelephone", "555 555 555",
        "customerServicesEmail", "cust.services@example.com"
    );

    @Mock
    AsylumCase asylumCase;
    @Mock
    CustomerServicesProvider customerServicesProvider;
    @Mock
    EmailAddressFinder emailAddressFinder;

    private HomeOfficeUpdateFtpaDecisionPersonalisation personalisation;

    @BeforeEach
    void setUp() {
        personalisation = new HomeOfficeUpdateFtpaDecisionPersonalisation(
            templateId, iaExUiFrontendUrl, customerServicesProvider, emailAddressFinder);
        initializePrefixesDetained(personalisation);
    }

    @Test
    void should_return_given_template_id() {
        assertEquals(templateId, personalisation.getTemplateId());
    }

    @Test
    void should_return_given_reference_id() {
        assertEquals(caseId + "_UPDATE_FTPA_DECISION_HOME_OFFICE_EMAIL", personalisation.getReferenceId(caseId));
    }

    @Test
    void should_return_home_office_ftpa_email_address() {
        when(emailAddressFinder.getListCaseFtpaHomeOfficeEmailAddress(asylumCase)).thenReturn(homeOfficeEmail);

        assertThat(personalisation.getRecipientsList(asylumCase)).containsExactly(homeOfficeEmail);
    }

    @Test
    void should_return_personalisation_when_all_information_given() {
        when(asylumCase.read(APPELLANT_IN_DETENTION, YesOrNo.class)).thenReturn(Optional.of(YesOrNo.NO));
        when(asylumCase.read(APPEAL_REFERENCE_NUMBER, String.class)).thenReturn(Optional.of(appealReferenceNumber));
        when(asylumCase.read(HOME_OFFICE_REFERENCE_NUMBER, String.class)).thenReturn(Optional.of(homeOfficeReferenceNumber));
        when(asylumCase.read(APPELLANT_GIVEN_NAMES, String.class)).thenReturn(Optional.of(appellantGivenNames));
        when(asylumCase.read(APPELLANT_FAMILY_NAME, String.class)).thenReturn(Optional.of(appellantFamilyName));
        when(customerServicesProvider.getCustomerServicesPersonalisation(asylumCase)).thenReturn(customerServices);

        Map<String, String> result = personalisation.getPersonalisation(asylumCase);

        assertThat(result)
            .containsAllEntriesOf(customerServices)
            .containsEntry("subjectPrefix", subjectPrefix)
            .containsEntry("appealReferenceNumber", appealReferenceNumber)
            .containsEntry("respondentReferenceNumber", homeOfficeReferenceNumber)
            .containsEntry("appellantGivenNames", appellantGivenNames)
            .containsEntry("appellantFamilyName", appellantFamilyName)
            .containsEntry("linkToService", iaExUiFrontendUrl)
            .hasSize(8);
    }

    @Test
    void should_return_detained_subject_prefix_when_appellant_in_detention() {
        when(asylumCase.read(APPELLANT_IN_DETENTION, YesOrNo.class)).thenReturn(Optional.of(YesOrNo.YES));
        when(customerServicesProvider.getCustomerServicesPersonalisation(asylumCase)).thenReturn(customerServices);

        assertThat(personalisation.getPersonalisation(asylumCase))
            .containsEntry("subjectPrefix", "Detained Appeal – Immigration and Asylum appeal");
    }

    @Test
    void should_return_empty_values_when_information_missing() {
        when(asylumCase.read(APPELLANT_IN_DETENTION, YesOrNo.class)).thenReturn(Optional.empty());
        when(asylumCase.read(APPEAL_REFERENCE_NUMBER, String.class)).thenReturn(Optional.empty());
        when(asylumCase.read(HOME_OFFICE_REFERENCE_NUMBER, String.class)).thenReturn(Optional.empty());
        when(asylumCase.read(APPELLANT_GIVEN_NAMES, String.class)).thenReturn(Optional.empty());
        when(asylumCase.read(APPELLANT_FAMILY_NAME, String.class)).thenReturn(Optional.empty());
        when(customerServicesProvider.getCustomerServicesPersonalisation(asylumCase)).thenReturn(customerServices);

        Map<String, String> result = personalisation.getPersonalisation(asylumCase);

        assertThat(result)
            .containsEntry("subjectPrefix", subjectPrefix)
            .containsEntry("appealReferenceNumber", "")
            .containsEntry("respondentReferenceNumber", "")
            .containsEntry("appellantGivenNames", "")
            .containsEntry("appellantFamilyName", "")
            .containsEntry("linkToService", iaExUiFrontendUrl);
    }

    @Test
    void should_throw_exception_when_asylum_case_is_null() {
        assertThrows(NullPointerException.class, () -> personalisation.getPersonalisation((AsylumCase) null));
    }
}
