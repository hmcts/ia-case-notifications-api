package uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils;

import com.google.common.collect.ImmutableMap;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.checkerframework.checker.nullness.qual.NonNull;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.RequiredFieldMissingException;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AppealType;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ApplyForCosts;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCase;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ContactPreference;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.DetentionFacility;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.DocumentTag;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.DocumentWithMetadata;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.DynamicList;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.FtpaDecisionOutcomeType;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.HearingCentre;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.JourneyType;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.OtherDetentionFacilityName;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.PinInPostDetails;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.RemissionDecision;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.CaseDetails;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.Event;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.NationalityGovUk;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.field.AddressUk;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.field.IdValue;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.field.NationalityFieldValue;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.field.YesOrNo;
import uk.gov.hmcts.reform.iacasenotificationsapi.infrastructure.AccessCodeGenerator;
import uk.gov.hmcts.reform.iacasenotificationsapi.infrastructure.controllers.querymanagement.CaseMessage;
import uk.gov.hmcts.reform.iacasenotificationsapi.infrastructure.controllers.querymanagement.CaseQueriesCollection;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import static java.lang.Math.min;
import static java.time.LocalDate.parse;
import static java.util.Collections.emptyList;
import static java.util.Collections.singleton;
import static java.util.stream.Collectors.joining;
import static org.apache.commons.lang3.StringUtils.isEmpty;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AppealType.DC;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AppealType.RP;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.*;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.DetentionFacility.OTHER;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.JourneyType.AIP;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.JourneyType.REP;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.RemissionDecision.APPROVED;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.RemissionDecision.PARTIALLY_APPROVED;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.RemissionDecision.REJECTED;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.Event.COMPLETE_CASE_REVIEW;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.Event.SEND_LATE_TIMELINE_NOTICE;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.field.YesOrNo.NO;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.field.YesOrNo.YES;

@Slf4j
public class AsylumCaseUtils {

    public static final String HOME_OFFICE = "Home office";
    public static final String LEGAL_REPRESENTATIVE = "Legal representative";
    public static final String JUDGE = "Tribunal";
    private static final String INCORRECT_APPLICANT_TYPE_ERROR_MESSAGE = "Correct applicant type is not present";
    private static final String INCORRECT_RESPONDENT_TYPE_ERROR_MESSAGE = "Correct respondent type is not present";
    public static final String D_MMM_YYYY = "d MMM yyyy";
    public static final String WITHDRAWN = "Withdrawn";

    private AsylumCaseUtils() {
        // prevent public constructor for Sonar
    }

    public static boolean isAppellantInDetention(AsylumCase asylumCase) {
        return asylumCase.read(APPELLANT_IN_DETENTION, YesOrNo.class).orElse(NO).equals(YES);
    }

    public static boolean isAcceleratedDetainedAppeal(AsylumCase asylumCase) {
        return asylumCase.read(IS_ACCELERATED_DETAINED_APPEAL, YesOrNo.class)
            .orElse(NO)
            .equals(YES);
    }

    public static boolean isLegalRepEjp(AsylumCase asylumCase) {
        return asylumCase.read(LEGAL_REP_REFERENCE_EJP, String.class).isPresent();
    }

    public static boolean isAgeAssessmentAppeal(AsylumCase asylumCase) {
        return (asylumCase.read(APPEAL_TYPE, AppealType.class)).orElse(null) == AppealType.AG;
    }

    public static boolean isInternalCase(AsylumCase asylumCase) {
        return asylumCase.read(IS_ADMIN, YesOrNo.class).map(isAdmin -> YES == isAdmin).orElse(false);
    }

    public static boolean isApplicationRefused24w(AsylumCase asylumCase) {
        return asylumCase.read(IS_REMOVAL_OF_24W_APPLICATION_REFUSED, YesOrNo.class).orElse(YesOrNo.NO)
            .equals(YesOrNo.YES);
    }

    public static boolean isNotInternalOrIsInternalWithLegalRepresentation(AsylumCase asylumCase) {
        return (!isInternalCase(asylumCase) ||
            isInternalCase(asylumCase) && hasBeenSubmittedAsLegalRepresentedInternalCase(asylumCase));
    }

    public static boolean inCountryAppeal(AsylumCase asylumCase) {
        return asylumCase.read(APPELLANT_IN_UK, YesOrNo.class)
            .map(value -> value.equals(YesOrNo.YES))
            .orElse(true);
    }

    public static boolean legalRepInCountryAppeal(AsylumCase asylumCase) {
        return asylumCase.read(LEGAL_REP_HAS_ADDRESS, YesOrNo.class)
            .map(value -> value.equals(YesOrNo.YES))
            .orElse(true);
    }

    public static boolean isAriaMigrated(AsylumCase asylumCase) {
        return asylumCase.read(IS_ARIA_MIGRATED, YesOrNo.class).map(isAdmin -> YES == isAdmin).orElse(false);
    }

    public static boolean isRemissionApproved(AsylumCase asylumCase) {
        Optional<RemissionDecision> remissionDecision = asylumCase.read(REMISSION_DECISION, RemissionDecision.class);

        return remissionDecision.isPresent() && remissionDecision.get().equals(RemissionDecision.APPROVED);
    }

    public static Optional<FtpaDecisionOutcomeType> getFtpaDecisionOutcomeType(AsylumCase asylumCase) {
        Optional<FtpaDecisionOutcomeType> ftpaDecisionOutcomeType = asylumCase
            .read(FTPA_RESPONDENT_DECISION_OUTCOME_TYPE, FtpaDecisionOutcomeType.class);
        if (ftpaDecisionOutcomeType.isPresent()) {
            return ftpaDecisionOutcomeType;
        }
        return asylumCase.read(FTPA_RESPONDENT_RJ_DECISION_OUTCOME_TYPE, FtpaDecisionOutcomeType.class);
    }

    public static boolean isAppealListed(AsylumCase asylumCase) {
        final Optional<HearingCentre> appealListed = asylumCase
            .read(AsylumCaseDefinition.LIST_CASE_HEARING_CENTRE, HearingCentre.class);

        return appealListed.isPresent();
    }

    public static String getDetentionFacilityName(AsylumCase asylumCase) {
        String detentionFacility = asylumCase.read(DETENTION_FACILITY, String.class)
            .orElse("");
        return switch (detentionFacility) {
            case "immigrationRemovalCentre" -> getFacilityName(IRC_NAME, asylumCase);
            case "prison" -> getFacilityName(PRISON_NAME, asylumCase);
            case "other" -> asylumCase.read(OTHER_DETENTION_FACILITY_NAME, OtherDetentionFacilityName.class)
                .orElseThrow(() -> new RequiredFieldMissingException("Other detention facility name is missing")).getOther();
            default -> throw new RequiredFieldMissingException("Detention Facility is missing");
        };
    }

    public static DocumentWithMetadata getLetterForNotification(AsylumCase asylumCase, DocumentTag documentTag) {
        Optional<List<IdValue<DocumentWithMetadata>>> optionalNotificationLetters = asylumCase.read(NOTIFICATION_ATTACHMENT_DOCUMENTS);
        return optionalNotificationLetters
            .orElse(emptyList())
            .stream()
            .map(IdValue::getValue)
            .filter(d -> d.getTag() == documentTag)
            .findFirst().orElseThrow(() -> new IllegalStateException(documentTag + " document not available"));
    }

    public static DocumentWithMetadata getBundledLetter(AsylumCase asylumCase, DocumentTag documentTag) {
        Optional<List<IdValue<DocumentWithMetadata>>> optionalNotificationLetters = asylumCase.read(LETTER_BUNDLE_DOCUMENTS);
        return optionalNotificationLetters
            .orElse(emptyList())
            .stream()
            .map(IdValue::getValue)
            .filter(d -> d.getTag() == documentTag)
            .findFirst().orElseThrow(() -> new IllegalStateException(documentTag + " document not available"));
    }

    private static String getFacilityName(AsylumCaseDefinition field, AsylumCase asylumCase) {
        return asylumCase.read(field, String.class)
            .orElseThrow(() -> new RequiredFieldMissingException(field.name() + " is missing"));
    }

    public static boolean isRepJourney(AsylumCase asylumCase) {

        return asylumCase
                .read(JOURNEY_TYPE, JourneyType.class)
                .map(type -> type == REP).orElse(true);
    }

    public static boolean isAipJourney(AsylumCase asylumCase) {

        return asylumCase
            .read(JOURNEY_TYPE, JourneyType.class)
            .map(type -> type == AIP).orElse(false);
    }

    public static List<IdValue<DocumentWithMetadata>> getAddendumEvidenceDocuments(AsylumCase asylumCase) {
        Optional<List<IdValue<DocumentWithMetadata>>> maybeExistingAdditionalEvidenceDocuments =
            asylumCase.read(ADDENDUM_EVIDENCE_DOCUMENTS);
        return maybeExistingAdditionalEvidenceDocuments.orElse(emptyList());

    }

    public static Optional<IdValue<DocumentWithMetadata>> getLatestAddendumEvidenceDocument(AsylumCase asylumCase) {
        List<IdValue<DocumentWithMetadata>> addendums = getAddendumEvidenceDocuments(asylumCase);

        if (addendums.isEmpty()) {
            return Optional.empty();
        }

        return addendums.stream().findFirst();
    }

    // This method uses the isEjp field which is set yes for EJP when a case is saved or no if paper form
    public static boolean isEjpCase(AsylumCase asylumCase) {
        return asylumCase.read(IS_EJP, YesOrNo.class).orElse(YesOrNo.NO) == YesOrNo.YES;
    }

    public static ImmutablePair<String, String> getApplicantAndRespondent(AsylumCase asylumCase, Function<AsylumCase, ApplyForCosts> retrieveApplyForCosts) {
        List<String> availableRoles = List.of(HOME_OFFICE, LEGAL_REPRESENTATIVE, JUDGE);

        ApplyForCosts applyForCosts = retrieveApplyForCosts.apply(asylumCase);

        final String applicantType = applyForCosts.getApplyForCostsApplicantType();
        final String respondentType = applyForCosts.getApplyForCostsRespondentRole();

        if (!availableRoles.contains(applicantType)) {
            throw new IllegalStateException(INCORRECT_APPLICANT_TYPE_ERROR_MESSAGE);
        }
        if (!availableRoles.contains(respondentType)) {
            throw new IllegalStateException(INCORRECT_RESPONDENT_TYPE_ERROR_MESSAGE);
        }

        return new ImmutablePair<>(applicantType, respondentType);
    }

    public static ApplyForCosts retrieveLatestApplyForCosts(AsylumCase asylumCase) {
        Optional<List<IdValue<ApplyForCosts>>> applyForCosts = asylumCase.read(APPLIES_FOR_COSTS);

        if (applyForCosts.isPresent()) {
            List<IdValue<ApplyForCosts>> applyForCostsList = applyForCosts.get();
            return applyForCostsList.getFirst().getValue();
        } else {
            throw new IllegalStateException("Applies for costs are not present");
        }
    }

    public static ApplyForCosts getApplicationById(AsylumCase asylumCase, AsylumCaseDefinition definition) {
        DynamicList applyForCostsDynamicList = asylumCase.read(definition, DynamicList.class)
            .orElseThrow(() -> new IllegalStateException(definition.value() + " is not present"));

        String applicationId = applyForCostsDynamicList.getValue().getCode();

        Optional<List<IdValue<ApplyForCosts>>> maybeApplyForCosts = asylumCase.read(APPLIES_FOR_COSTS);

        return maybeApplyForCosts
            .orElseThrow(() -> new IllegalStateException("appliesForCost are not present"))
            .stream()
            .filter(applyForCosts -> applyForCosts.getId().equals(applicationId))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("Apply for costs with id " + applicationId + " not found"))
            .getValue();
    }

    public static boolean isLoggedUserIsHomeOffice(AsylumCase asylumCase, Function<AsylumCase, ApplyForCosts> retrieveApplyForCosts) {
        ApplyForCosts selectedApplication = retrieveApplyForCosts.apply(asylumCase);

        if (selectedApplication.getLoggedUserRole().equals(HOME_OFFICE)) {
            return true;
        } else if (selectedApplication.getLoggedUserRole().equals(LEGAL_REPRESENTATIVE)) {
            return false;
        }
        throw new IllegalStateException(INCORRECT_APPLICANT_TYPE_ERROR_MESSAGE);
    }

    public static PinInPostDetails generateAppellantPinIfNotPresent(AsylumCase asylumCase) {
        if (asylumCase.read(APPELLANT_PIN_IN_POST, PinInPostDetails.class).isEmpty()) {
            asylumCase.write(APPELLANT_PIN_IN_POST, PinInPostDetails.builder()
                .accessCode(AccessCodeGenerator.generateAccessCode())
                .expiryDate(LocalDate.now().plusDays(30).toString())
                .pinUsed(YesOrNo.NO)
                .build());
        }

        return asylumCase.read(APPELLANT_PIN_IN_POST, PinInPostDetails.class)
            .orElseThrow(() -> new IllegalStateException("Failed to generate appellantPinInPost."));
    }


    public static PinInPostDetails generateJoinAppealPinIfNotPresentOrUsed(AsylumCase asylumCase) {
        YesOrNo isPinUsedOrMissing = asylumCase.read(JOIN_APPEAL_PIN, PinInPostDetails.class)
            .map(PinInPostDetails::getPinUsed)
            .orElse(YES);
        if (isPinUsedOrMissing.equals(YES)) {
            asylumCase.write(JOIN_APPEAL_PIN, PinInPostDetails.builder()
                .accessCode(AccessCodeGenerator.generateAccessCode())
                .expiryDate(LocalDate.now().plusDays(30).toString())
                .pinUsed(YesOrNo.NO)
                .build());
        }

        return asylumCase.read(JOIN_APPEAL_PIN, PinInPostDetails.class)
            .orElseThrow(() -> new IllegalStateException("Failed to generate joinAppealPin."));
    }

    public static boolean isSubmissionOutOfTime(AsylumCase asylumCase) {
        return asylumCase.read(SUBMISSION_OUT_OF_TIME, YesOrNo.class).orElse(NO).equals(YES);
    }

    public static List<String> getAppellantAddressAsList(final AsylumCase asylumCase) {
        AddressUk address = asylumCase
            .read(AsylumCaseDefinition.APPELLANT_ADDRESS, AddressUk.class)
            .orElseThrow(() -> new IllegalStateException("appellantAddress is not present"));

        List<String> appellantAddressAsList = new ArrayList<>();

        appellantAddressAsList.add(getAppellantName(asylumCase));

        appellantAddressAsList.add(address.getAddressLine1().orElseThrow(() -> new IllegalStateException("appellantAddress line 1 is not present")));
        String addressLine2 = address.getAddressLine2().orElse(null);
        String addressLine3 = address.getAddressLine3().orElse(null);

        if (addressLine2 != null) {
            appellantAddressAsList.add(addressLine2);
        }
        if (addressLine3 != null) {
            appellantAddressAsList.add(addressLine3);
        }
        appellantAddressAsList.add(address.getPostTown().orElseThrow(() -> new IllegalStateException("appellantAddress postTown is not present")));
        appellantAddressAsList.add(address.getPostCode().orElseThrow(() -> new IllegalStateException("appellantAddress postCode is not present")));

        return appellantAddressAsList;
    }

    public static List<String> getLegalRepresentativeAddressAsList(final AsylumCase asylumCase) {
        AddressUk address = asylumCase
            .read(LEGAL_REP_ADDRESS_U_K, AddressUk.class)
            .orElseThrow(() -> new IllegalStateException("legalRepAddressUK is not present"));

        List<String> legalRepAddressAsList = new ArrayList<>();

        legalRepAddressAsList.add(address.getAddressLine1().orElseThrow(() -> new IllegalStateException("legalRepAddress line 1 is not present")));
        String addressLine2 = address.getAddressLine2().orElse(null);
        String addressLine3 = address.getAddressLine3().orElse(null);

        if (addressLine2 != null) {
            legalRepAddressAsList.add(addressLine2);
        }
        if (addressLine3 != null) {
            legalRepAddressAsList.add(addressLine3);
        }
        legalRepAddressAsList.add(address.getPostTown().orElseThrow(() -> new IllegalStateException("legalRepAddress postTown is not present")));
        legalRepAddressAsList.add(address.getPostCode().orElseThrow(() -> new IllegalStateException("legalRepAddress postCode is not present")));

        return legalRepAddressAsList;
    }

    public static List<String> getLegalRepresentativeAddressOocAsList(final AsylumCase asylumCase) {

        String addressLine1 = asylumCase
            .read(OOC_ADDRESS_LINE_1, String.class)
            .orElseThrow(() -> new IllegalStateException("Ooc Legal Rep Address line 1 is not present"));

        String addressLine2 = asylumCase
            .read(OOC_ADDRESS_LINE_2, String.class)
            .orElseThrow(() -> new IllegalStateException("Ooc Legal Rep Address line 2 is not present"));

        List<String> legalRepAddressAsList = new ArrayList<>();

        legalRepAddressAsList.add(addressLine1);
        legalRepAddressAsList.add(addressLine2);

        String addressLine3 = asylumCase
            .read(OOC_ADDRESS_LINE_3, String.class)
            .orElse(null);

        String addressLine4 = asylumCase
            .read(OOC_ADDRESS_LINE_4, String.class)
            .orElse(null);

        NationalityGovUk oocLrCountryGovUkAdminJ = NationalityGovUk.valueOf(asylumCase
            .read(OOC_LR_COUNTRY_GOV_UK_ADMIN_J, NationalityFieldValue.class)
            .orElseThrow(() -> new IllegalStateException("oocLrCountryGovUkAdminJ is not present")).getCode());

        if (addressLine3 != null) {
            legalRepAddressAsList.add(addressLine3);
        }
        if (addressLine4 != null) {
            legalRepAddressAsList.add(addressLine4);
        }
        legalRepAddressAsList.add(oocLrCountryGovUkAdminJ.toString());

        return legalRepAddressAsList;
    }

    public static String convertAsylumCaseFeeValue(String amountFromAsylumCase) {
        return StringUtils.isNotBlank(amountFromAsylumCase)
            ? new BigDecimal(String.valueOf(Double.parseDouble(amountFromAsylumCase) / 100))
            .setScale(2, RoundingMode.DOWN).toString()
            : "";
    }

    public static String calculateFeeDifference(String originalFeeTotal, String newFeeTotal) {
        try {

            BigDecimal originalFee = new BigDecimal(String.valueOf(Double.parseDouble(originalFeeTotal) / 100));
            BigDecimal newFee = new BigDecimal(String.valueOf(Double.parseDouble(newFeeTotal) / 100));
            BigDecimal difference = originalFee.subtract(newFee).abs();
            return difference.setScale(2, RoundingMode.DOWN).toString();

        } catch (NumberFormatException e) {

            return "0.00";
        }
    }

    public static boolean hasAppellantAddressInCountryOrOutOfCountry(AsylumCase asylumCase) {
        boolean appellantHasFixedUkAddress = asylumCase.read(APPELLANT_HAS_FIXED_ADDRESS, YesOrNo.class)
            .map(flag -> flag.equals(YES))
            .orElse(false);

        boolean appellantHasFixedOutOfCountryAddress = asylumCase.read(APPELLANT_HAS_FIXED_ADDRESS_ADMIN_J, YesOrNo.class)
            .map(flag -> flag.equals(YES))
            .orElse(false);

        return appellantHasFixedUkAddress || appellantHasFixedOutOfCountryAddress || isDetainedInFacilityType(asylumCase, OTHER);
    }

    public static Set<String> getAppellantAddressInCountryOrOoc(final AsylumCase asylumCase) {
        return inCountryAppeal(asylumCase) ? singleton(getAppellantAddressAsList(asylumCase)
            .stream()
            .map(item -> item.replaceAll("\\s", ""))
            .collect(joining("_"))) :
            singleton(getAppellantAddressAsListOoc(asylumCase).stream()
                .map(item -> item.replaceAll("\\s", "")).collect(joining("_")));
    }

    public static Set<String> getLegalRepAddressInCountryOrOoc(final AsylumCase asylumCase) {
        if (legalRepInCountryAppeal(asylumCase)) {
            return singleton(getLegalRepresentativeAddressAsList(asylumCase)
                .stream()
                .map(item -> item.replaceAll("\\s", ""))
                .collect(joining("_")));
        }
        return singleton(getLegalRepresentativeAddressOocAsList(asylumCase)
            .stream()
            .map(item -> item.replaceAll("\\s", ""))
            .collect(joining("_")));
    }

    public static String getLegalRepEmailInternalOrLegalRepJourney(final AsylumCase asylumCase) {
        if (isInternalCase(asylumCase) && hasBeenSubmittedAsLegalRepresentedInternalCase(asylumCase)) {
            return asylumCase.read(LEGAL_REP_EMAIL, String.class).orElseThrow(() -> new IllegalStateException("legalRepEmail is not present"));
        } else if (isInternalCase(asylumCase) && !hasBeenSubmittedAsLegalRepresentedInternalCase(asylumCase)) {
            return StringUtils.EMPTY;
        } else {
            return asylumCase.read(LEGAL_REPRESENTATIVE_EMAIL_ADDRESS, String.class).orElseThrow(() -> new IllegalStateException("legalRepresentativeEmailAddress is not present"));
        }
    }

    public static String getLegalRepEmailInternalOrLegalRepJourneyNonMandatory(final AsylumCase asylumCase) {
        return isInternalCase(asylumCase) && hasBeenSubmittedAsLegalRepresentedInternalCase(asylumCase) ? asylumCase.read(LEGAL_REP_EMAIL, String.class).orElse("")
            : asylumCase.read(LEGAL_REPRESENTATIVE_EMAIL_ADDRESS, String.class).orElse("");
    }

    public static boolean isDecisionWithoutHearingAppeal(AsylumCase asylumCase) {
        return asylumCase.read(IS_DECISION_WITHOUT_HEARING, YesOrNo.class)
            .map(yesOrNo -> YES == yesOrNo).orElse(false);
    }

    public static boolean hasBeenSubmittedByAppellantInternalCase(AsylumCase asylumCase) {
        return asylumCase.read(APPELLANTS_REPRESENTATION, YesOrNo.class)
            .map(yesOrNo -> YES == yesOrNo).orElse(false);
    }

    public static boolean hasBeenSubmittedAsLegalRepresentedInternalCase(AsylumCase asylumCase) {
        Boolean isInternal = asylumCase.read(IS_ADMIN, YesOrNo.class)
            .map(yesOrNo -> Objects.equals(YES, yesOrNo))
            .orElse(false);

        Boolean isLegallyRepresented = asylumCase.read(APPELLANTS_REPRESENTATION, YesOrNo.class)
            .map(yesOrNo -> Objects.equals(NO, yesOrNo))
            .orElse(false);

        return isInternal && isLegallyRepresented;
    }

    public static List<String> getAppellantOrLegalRepAddressLetterPersonalisation(AsylumCase asylumCase) {
        boolean appellantRepresentation = hasBeenSubmittedByAppellantInternalCase(asylumCase);
        List<String> address;
        // Internal appellant no representation - use appellant address
        if (appellantRepresentation) {
            address = inCountryAppeal(asylumCase) ?
                    getAppellantAddressAsList(asylumCase) :
                    getAppellantAddressAsListOoc(asylumCase);
            // Internal appellant has representation - use legal rep address
        } else {
            address = legalRepInCountryAppeal(asylumCase) ?
                    getLegalRepresentativeAddressAsList(asylumCase) :
                    getLegalRepresentativeAddressOocAsList(asylumCase);
        }
        return address;
    }

    public static String normalizeDecisionHearingOptionText(String decisionHearingFeeOption) {
        if ("decisionWithHearing".equals(decisionHearingFeeOption)) {
            return "Decision with hearing";
        } else if ("decisionWithoutHearing".equals(decisionHearingFeeOption)) {
            return "Decision without hearing";
        } else {
            return "";
        }
    }

    public static boolean isDetainedInOneOfFacilityTypes(AsylumCase asylumCase, DetentionFacility... facilityTypes) {
        for (DetentionFacility facilityType : facilityTypes) {
            if (isDetainedInFacilityType(asylumCase, facilityType)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isDetainedInFacilityType(AsylumCase asylumCase, DetentionFacility facilityType) {
        if (!isAppellantInDetention(asylumCase)) {
            return false;
        }
        String detentionFacility = asylumCase.read(DETENTION_FACILITY, String.class).orElse("none");

        return detentionFacility.equals(facilityType.getValue());
    }

    public static Boolean isFeeExemptAppeal(AsylumCase asylumCase) {
        return asylumCase
            .read(APPEAL_TYPE, AppealType.class)
            .map(type -> type == RP || type == DC).orElse(false);
    }

    public static boolean isHearingChannel(AsylumCase asylumCase, String hearingChannelCode) {
        return asylumCase.read(HEARING_CHANNEL, DynamicList.class)
            .map(hearingChannels -> hearingChannels.getValue().getCode().equals(hearingChannelCode))
            .orElse(false);
    }

    public static boolean isCmrHearingInPerson(AsylumCase asylumCase) {
        return isCmrHearingChannel(asylumCase, "INTER");
    }

    public static boolean isCmrHearingInPersonOrRemote(AsylumCase asylumCase) {
        return isCmrHearingChannel(asylumCase, "INTER")
                || isCmrHearingChannel(asylumCase, "VID")
                || isCmrHearingChannel(asylumCase, "TEL");
    }

    public static boolean isCmrHearingChannel(AsylumCase asylumCase, String hearingChannelCode) {
        return asylumCase.read(CMR_HEARING_CHANNEL, DynamicList.class)
                .map(hearingChannels -> hearingChannels.getValue().getCode().equals(hearingChannelCode))
                .orElse(false);
    }

    public static boolean isReppedAppellantEmailPreferred(AsylumCase asylumCase) {
        return asylumCase.read(CONTACT_PREFERENCE, ContactPreference.class)
                .map(contactPreference -> ContactPreference.WANTS_EMAIL == contactPreference)
                .orElse(false)
                && asylumCase.read(EMAIL, String.class).isPresent();
    }

    public static boolean isReppedAppellantSmsPreferred(AsylumCase asylumCase) {
        return asylumCase.read(CONTACT_PREFERENCE, ContactPreference.class)
                .map(contactPreference -> ContactPreference.WANTS_SMS == contactPreference)
                .orElse(false)
                && asylumCase.read(MOBILE_NUMBER, String.class).isPresent();
    }

    public static Boolean remissionDecisionPartiallyGrantedOrRefused(AsylumCase asylumCase) {
        return asylumCase.read(REMISSION_DECISION, RemissionDecision.class)
            .map(decision -> PARTIALLY_APPROVED == decision || REJECTED == decision)
            .orElse(false);
    }

    public static Boolean remissionDecisionPartiallyGranted(AsylumCase asylumCase) {
        return asylumCase.read(REMISSION_DECISION, RemissionDecision.class)
            .map(decision -> PARTIALLY_APPROVED == decision)
            .orElse(false);
    }

    public static Boolean remissionDecisionGranted(AsylumCase asylumCase) {
        return asylumCase.read(REMISSION_DECISION, RemissionDecision.class)
            .map(decision -> APPROVED == decision)
            .orElse(false);
    }

    public static boolean isInternalNonDetainedCase(AsylumCase asylumCase) {
        return isInternalCase(asylumCase) && !isAppellantInDetention(asylumCase);
    }

    public static boolean internalNonDetainedWithAddressAvailable(AsylumCase asylumCase) {
        return hasAppellantAddressInCountryOrOutOfCountry(asylumCase) && isInternalNonDetainedCase(asylumCase);
    }

    public static boolean isHearingDetailsUpdated(AsylumCase asylumCase,
                                                  Optional<CaseDetails<AsylumCase>> caseDetailsBefore) {
        boolean result = false;
        if (caseDetailsBefore.isPresent()) {
            AsylumCase asylumCaseBefore = caseDetailsBefore.get().getCaseData();
            result = !asylumCase.read(LIST_CASE_HEARING_CENTRE, HearingCentre.class)
                .equals(asylumCaseBefore.read(LIST_CASE_HEARING_CENTRE, HearingCentre.class))
                || !asylumCase.read(LIST_CASE_HEARING_DATE, String.class)
                .equals(asylumCaseBefore.read(LIST_CASE_HEARING_DATE, String.class))
                || !asylumCase.read(HEARING_CHANNEL, DynamicList.class)
                .equals(asylumCaseBefore.read(HEARING_CHANNEL, DynamicList.class));
        }
        return result;
    }

    private static List<String> getAppellantAddressAsListOoc(final AsylumCase asylumCase) {

        String oocAddressLine1 = asylumCase
            .read(ADDRESS_LINE_1_ADMIN_J, String.class)
            .orElseThrow(() -> new IllegalStateException("OOC Address line 1 is not present"));

        String oocAddressLine2 = asylumCase
            .read(ADDRESS_LINE_2_ADMIN_J, String.class)
            .orElseThrow(() -> new IllegalStateException("OOC Address line 2 is not present"));

        List<String> appellantAddressAsList = new ArrayList<>();

        appellantAddressAsList.add(getAppellantName(asylumCase));

        appellantAddressAsList.add(oocAddressLine1);
        appellantAddressAsList.add(oocAddressLine2);

        String oocAddressLine3 = asylumCase
            .read(ADDRESS_LINE_3_ADMIN_J, String.class)
            .orElse(null);

        String oocAddressLine4 = asylumCase
            .read(ADDRESS_LINE_4_ADMIN_J, String.class)
            .orElse(null);

        NationalityGovUk oocAddressCountry = NationalityGovUk.valueOf(asylumCase
            .read(COUNTRY_GOV_UK_OOC_ADMIN_J, NationalityFieldValue.class)
            .orElseThrow(() -> new IllegalStateException("OOC Address country is not present")).getCode());

        if (oocAddressLine3 != null) {
            appellantAddressAsList.add(oocAddressLine3);
        }
        if (oocAddressLine4 != null) {
            appellantAddressAsList.add(oocAddressLine4);
        }
        appellantAddressAsList.add(oocAddressCountry.toString());

        return appellantAddressAsList;
    }

    private static String getAppellantName(AsylumCase asylumCase) {
        String appellantGivenNames = asylumCase.read(AsylumCaseDefinition.APPELLANT_GIVEN_NAMES, String.class).orElse("");
        String appellantFamilyName = asylumCase.read(AsylumCaseDefinition.APPELLANT_FAMILY_NAME, String.class).orElse("");
        String fullName = appellantGivenNames + " " + appellantFamilyName;
        return fullName.substring(0, min(fullName.length(), 42));
    }

    public static @NonNull String getCompleteCasedReviewDate(AsylumCase asylumCase) {
        final String reviewDate = asylumCase
            .read(AsylumCaseDefinition.COMPLETE_CASE_REVIEW_DATE, String.class)
            .orElseThrow(() -> new IllegalStateException("Complete CaseReview Date is not present"));
        return LocalDate.parse(reviewDate).format(DateTimeFormatter.ofPattern(D_MMM_YYYY));
    }

    public static boolean hasCompleteCaseReviewDate(AsylumCase asylumCase) {
        return asylumCase.read(AsylumCaseDefinition.COMPLETE_CASE_REVIEW_DATE, String.class).isPresent();
    }

    public static boolean hasStf24WeeksStatus(AsylumCase asylumCase) {
        Optional<YesOrNo> read = asylumCase.read(STF_24W_CURRENT_STATUS_AUTO_GENERATED, YesOrNo.class);
        return read.map(value -> value.equals(YES)).orElse(false);
    }

    public static boolean wasPreviouslyStf24WeeksStatus(AsylumCase asylumCase) {
        Optional<YesOrNo> read = asylumCase.read(STF_24W_PREVIOUS_STATUS_WAS_YES_AUTO_GENERATED, YesOrNo.class);
        return read.map(value -> value.equals(YES)).orElse(false);
    }

    public static String getAppealReceivedDate(AsylumCase asylumCase) {
        String tribunalReceivedDate = getCaseDateDate(asylumCase, TRIBUNAL_RECEIVED_DATE);
        String appealReceivedDate;
        if (isEmpty(tribunalReceivedDate)) {
            appealReceivedDate = getCaseDateDate(asylumCase, APPEAL_SUBMISSION_DATE);
        } else {
            appealReceivedDate = tribunalReceivedDate;
        }

        if (isEmpty(appealReceivedDate)) {
            throw new IllegalStateException("Received date  is not present");
        }
        return LocalDate.parse(appealReceivedDate).format(DateTimeFormatter.ofPattern(D_MMM_YYYY));
    }

    public static String getHomeOfficeDecisionDate(AsylumCase asylumCase) {
        final String homeOfficeDecisionDate = getCaseDateDate(asylumCase, HOME_OFFICE_DECISION_DATE);
        return LocalDate.parse(homeOfficeDecisionDate).format(DateTimeFormatter.ofPattern(D_MMM_YYYY));
    }

    public static String populateStatutoryTimeFrame24wDate(AsylumCase asylumCase) {
        String tribunalReceivedDate = getCaseDateDate(asylumCase, TRIBUNAL_RECEIVED_DATE);
        String stf24WeeksAddedToDate;
        if (isEmpty(tribunalReceivedDate)) {
            String appealSubmissionDate = getCaseDateDate(asylumCase, APPEAL_SUBMISSION_DATE);
            stf24WeeksAddedToDate = add24WeeksToDate(appealSubmissionDate);
        } else {
            stf24WeeksAddedToDate = add24WeeksToDate(tribunalReceivedDate);
        }
        return stf24WeeksAddedToDate;
    }

    public static void buildAddressForIccLetter(AsylumCase asylumCase, ImmutableMap.Builder<String, String> builder) {
        if (hasBeenSubmittedByAppellantInternalCase(asylumCase)) {
            buildAddressForAppellantIccLetter(asylumCase, builder);
        } else {
            buildAddressForLegalRepIccLetter(asylumCase, builder);
        }
    }

    public static void buildAddressForAppellantIccLetter(AsylumCase asylumCase, ImmutableMap.Builder<String, String> builder) {
        List<String> address = inCountryAppeal(asylumCase) ?
            getAppellantAddressAsList(asylumCase) :
            getAppellantAddressAsListOoc(asylumCase);

        for (int i = 0; i < address.size(); i++) {
            builder.put("address_line_" + (i + 1), address.get(i));
        }
    }


    public static void buildAddressForLegalRepIccLetter(AsylumCase asylumCase, ImmutableMap.Builder<String, String> builder) {
        List<String> address = legalRepInCountryAppeal(asylumCase)
            ? getLegalRepresentativeAddressAsList(asylumCase)
            : getLegalRepresentativeAddressOocAsList(asylumCase);

        for (int i = 0; i < address.size(); i++) {
            builder.put("address_line_" + (i + 1), address.get(i));
        }
    }

    public static boolean isCaseReviewFor24WeeksCase(Event event, AsylumCase asylumCase) {
        boolean hasStf24W = AsylumCaseUtils.hasStf24WeeksStatus(asylumCase);
        return List.of(SEND_LATE_TIMELINE_NOTICE, COMPLETE_CASE_REVIEW).contains(event)
            && hasStf24W;
    }

    private static String getCaseDateDate(AsylumCase asylumCase, AsylumCaseDefinition asylumCaseDefinition) {
        return asylumCase
            .read(asylumCaseDefinition, String.class)
            .orElse("");
    }

    private static String add24WeeksToDate(String date) {
        LocalDate appealDate = parse(date);
        LocalDate stf24WeeksDate = appealDate.plusWeeks(24);
        return stf24WeeksDate.format(DateTimeFormatter.ofPattern(D_MMM_YYYY));
    }

    private static CaseMessage getLatestQuery(List<IdValue<CaseMessage>> queries) {
        Optional<CaseMessage> latestMessage =
            queries.stream()
                .map(IdValue::getValue)
                .filter(Objects::nonNull)
                .max(Comparator.comparing(m ->
                    Optional.ofNullable(m.getCreatedOn()).orElse(OffsetDateTime.MIN)
                ));

        return latestMessage.orElse(null);
    }

    public static boolean isLatestQueryFromStaff(AsylumCase asylumCase) {
        List<IdValue<CaseMessage>> queries =
            asylumCase.read(QM_LEGAL_REPRESENTATIVE_QUERIES, CaseQueriesCollection.class)
                .map(CaseQueriesCollection::getCaseMessages)
                .orElse(Collections.emptyList());
        CaseMessage message = getLatestQuery(queries);

        if (message == null) {
            return false;
        } else {
            return Optional.ofNullable(message.getIsHmctsStaff()).orElse(NO).equals(YES);
        }
    }


    public static boolean isLatestQueryOutgoingComms(AsylumCase asylumCase) {
        List<IdValue<CaseMessage>> queries =
            asylumCase.read(QM_LEGAL_REPRESENTATIVE_QUERIES, CaseQueriesCollection.class)
                .map(CaseQueriesCollection::getCaseMessages)
                .orElse(Collections.emptyList());
        CaseMessage message = getLatestQuery(queries);

        if (message == null) {
            return false;
        }

        if (message.getParentId() != null) {
            return Optional.ofNullable(message.getIsHmctsStaff()).orElse(NO).equals(YES);
        } else {
            return queries.stream().map(IdValue::getValue)
                .filter(query -> query.getId().equals(message.getId()))
                .findFirst()
                .map(caseMessage -> Optional.ofNullable(caseMessage.getIsHmctsStaff()).orElse(NO).equals(YES))
                .orElse(false);
        }
    }
}
