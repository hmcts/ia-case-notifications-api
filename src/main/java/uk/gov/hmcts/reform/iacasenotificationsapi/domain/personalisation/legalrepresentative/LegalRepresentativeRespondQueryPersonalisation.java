package uk.gov.hmcts.reform.iacasenotificationsapi.domain.personalisation.legalrepresentative;

import com.google.common.collect.ImmutableMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCase;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition;

import java.util.Map;

import static java.util.Objects.requireNonNull;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.AsylumCaseUtils.isLatestQueryOutgoingComms;


@Service
public class LegalRepresentativeRespondQueryPersonalisation implements LegalRepresentativeEmailNotificationPersonalisation {

    private final String legalRepresentativeRespondQueryTemplateId;
    private final String legalRepresentativeQueryFromTribunalTemplateId;
    private final String iaExUiFrontendUrl;

    public LegalRepresentativeRespondQueryPersonalisation(
        @Value("${govnotify.template.queryResponseFromTribunal.legalRep.email}") String legalRepresentativeRespondQueryTemplateId,
        @Value("${govnotify.template.raiseQueryFromTribunal.legalRep.email}") String legalRepresentativeQueryFromTribunalTemplateId,
        @Value("${iaExUiFrontendUrl}") String iaExUiFrontendUrl) {
        this.legalRepresentativeRespondQueryTemplateId = legalRepresentativeRespondQueryTemplateId;
        this.legalRepresentativeQueryFromTribunalTemplateId = legalRepresentativeQueryFromTribunalTemplateId;
        this.iaExUiFrontendUrl = iaExUiFrontendUrl;
    }

    @Override
    public String getReferenceId(Long caseId) {
        return caseId + "_LR_RESPOND_QUERY_EMAIL_NOTIFICATION";
    }

    @Override
    public String getTemplateId(AsylumCase asylumCase) {
        return isLatestQueryOutgoingComms(asylumCase)
            ? legalRepresentativeQueryFromTribunalTemplateId
            : legalRepresentativeRespondQueryTemplateId;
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
