package uk.gov.hmcts.reform.iacasenotificationsapi.domain.personalisation.legalrepresentative;

import com.google.common.collect.ImmutableMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCase;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition;

import java.util.Map;

import static java.util.Objects.requireNonNull;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.AsylumCaseUtils.isLatestQueryFromStaff;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.AsylumCaseUtils.isLatestQueryOutgoingComms;


@Service
public class LegalRepresentativeRaiseQueryPersonalisation implements LegalRepresentativeEmailNotificationPersonalisation {

    private final String legalRepresentativeRaiseQueryTemplateId;
    private final String legalRepresentativeRespondToTribunalTemplateId;
    private final String legalRepresentativeRaiseQueryFromTribunalTemplateId;
    private final String iaExUiFrontendUrl;

    public LegalRepresentativeRaiseQueryPersonalisation(
        @Value("${govnotify.template.raiseQueryToTribunal.legalRep.email}") String legalRepresentativeRaiseQueryTemplateId,
        @Value("${govnotify.template.queryResponseToTribunal.legalRep.email}") String legalRepresentativeRespondToTribunalTemplateId,
        @Value("${govnotify.template.raiseQueryFromTribunal.legalRep.email}") String legalRepresentativeRaiseQueryFromTribunalTemplateId,
        @Value("${iaExUiFrontendUrl}") String iaExUiFrontendUrl
    ) {
        this.legalRepresentativeRaiseQueryTemplateId = legalRepresentativeRaiseQueryTemplateId;
        this.legalRepresentativeRespondToTribunalTemplateId = legalRepresentativeRespondToTribunalTemplateId;
        this.legalRepresentativeRaiseQueryFromTribunalTemplateId = legalRepresentativeRaiseQueryFromTribunalTemplateId;
        this.iaExUiFrontendUrl = iaExUiFrontendUrl;
    }

    @Override
    public String getReferenceId(Long caseId) {
        return caseId + "_LR_RAISE_QUERY_EMAIL_NOTIFICATION";
    }

    @Override
    public String getTemplateId(AsylumCase asylumCase) {
        boolean isStaff = isLatestQueryFromStaff(asylumCase);
        boolean isOutgoingComms = isLatestQueryOutgoingComms(asylumCase);
        if (isStaff && isOutgoingComms) {
            return legalRepresentativeRaiseQueryFromTribunalTemplateId;
        }
        return isOutgoingComms
            ? legalRepresentativeRespondToTribunalTemplateId
            : legalRepresentativeRaiseQueryTemplateId;
    }

    @Override
    public Map<String, String> getPersonalisation(AsylumCase asylumCase) {
        requireNonNull(asylumCase, "asylumCase must not be null");

        return ImmutableMap.<String, String>builder().put("appealReferenceNumber",
                asylumCase.read(AsylumCaseDefinition.APPEAL_REFERENCE_NUMBER, String.class).orElse(""))
            .put("legalRepReferenceNumber",
                asylumCase.read(AsylumCaseDefinition.LEGAL_REP_REFERENCE_NUMBER, String.class).orElse(""))
            .put("appellantGivenNames",
                asylumCase.read(AsylumCaseDefinition.APPELLANT_GIVEN_NAMES, String.class).orElse(""))
            .put("appellantFamilyName",
                asylumCase.read(AsylumCaseDefinition.APPELLANT_FAMILY_NAME, String.class).orElse(""))
            .put("linkToOnlineService", iaExUiFrontendUrl)
            .build();
    }
}
