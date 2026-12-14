package uk.gov.hmcts.reform.iacasenotificationsapi.component;

import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;
import uk.gov.hmcts.reform.iacasenotificationsapi.component.testutils.SpringBootIntegrationTest;
import uk.gov.hmcts.reform.iacasenotificationsapi.component.testutils.WithDocumentDownloadStub;
import uk.gov.hmcts.reform.iacasenotificationsapi.component.testutils.WithIdamStub;
import uk.gov.hmcts.reform.iacasenotificationsapi.component.testutils.WithNotificationEmailStub;
import uk.gov.hmcts.reform.iacasenotificationsapi.component.testutils.WithServiceAuthStub;
import uk.gov.hmcts.reform.iacasenotificationsapi.component.testutils.WithUserDetailsStub;
import uk.gov.hmcts.reform.iacasenotificationsapi.component.testutils.fixtures.AsylumCaseForTest;
import uk.gov.hmcts.reform.iacasenotificationsapi.component.testutils.fixtures.CallbackForTest;
import uk.gov.hmcts.reform.iacasenotificationsapi.component.testutils.fixtures.PreSubmitCallbackResponseForTest;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCase;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ContactPreference;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.DocumentTag;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.DocumentWithMetadata;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.HearingCentre;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.JourneyType;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.Subscriber;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.SubscriberType;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.Event;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.callback.Callback;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.field.AddressUk;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.field.Document;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.field.IdValue;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.field.NationalityFieldValue;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.field.YesOrNo;
import uk.gov.hmcts.reform.iacasenotificationsapi.infrastructure.DateTimeExtractor;
import uk.gov.hmcts.reform.iacasenotificationsapi.infrastructure.HearingDetailsFinder;
import uk.gov.hmcts.reform.iacasenotificationsapi.infrastructure.clients.GovNotifyNotificationSender;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.util.MimeTypeUtils.APPLICATION_JSON_VALUE;
import static uk.gov.hmcts.reform.iacasenotificationsapi.component.testutils.fixtures.AsylumCaseForTest.anAsylumCase;
import static uk.gov.hmcts.reform.iacasenotificationsapi.component.testutils.fixtures.CallbackForTest.CallbackForTestBuilder.callback;
import static uk.gov.hmcts.reform.iacasenotificationsapi.component.testutils.fixtures.CaseDetailsForTest.CaseDetailsForTestBuilder.someCaseDetailsWith;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.APPEAL_REFERENCE_NUMBER;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.APPEAL_SUBMISSION_DATE;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.APPELLANTS_REPRESENTATION;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.APPELLANT_IN_UK;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.COMPLETE_CASE_REVIEW_DATE;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.CONTACT_PREFERENCE;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.CURRENT_CASE_STATE_VISIBLE_TO_HOME_OFFICE_ALL;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.EMAIL;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.HEARING_CENTRE;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.HOME_OFFICE_DECISION_DATE;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.IS_ADMIN;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.JOURNEY_TYPE;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.LEGAL_REPRESENTATIVE_EMAIL_ADDRESS;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.LEGAL_REP_EMAIL;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.LEGAL_REP_HAS_ADDRESS;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.LETTER_BUNDLE_DOCUMENTS;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.LIST_CASE_HEARING_CENTRE;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.MOBILE_NUMBER;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.NOTIFICATIONS_SENT;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.STF_24W_CURRENT_STATUS_AUTO_GENERATED;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.SUBSCRIPTIONS;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.TRIBUNAL_RECEIVED_DATE;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.Event.COMPLETE_CASE_REVIEW;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.Event.LIST_CASE;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.Event.REMOVE_STATUTORY_TIMEFRAME_24_WEEKS;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.Event.REVIEW_HEARING_REQUIREMENTS;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.Event.UPLOAD_ADDITIONAL_EVIDENCE;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.Event.UPLOAD_ADDITIONAL_EVIDENCE_HOME_OFFICE;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.State.APPEAL_SUBMITTED;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.REMOVE_STATUTORY_TIMEFRAME_24WEEKS_APPELLANT_EMAIL;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.REMOVE_STATUTORY_TIMEFRAME_24WEEKS_APPELLANT_SMS;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.REMOVE_STATUTORY_TIMEFRAME_24WEEKS_LEGAL_REP_EMAIL;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_EMAIL;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_LEGAL_REP_COPY_EMAIL;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_LEGAL_REP_COPY_LETTER;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_LETTER;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_SMS;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_LEGAL_REP_EMAIL;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_LEGAL_REP_LETTER;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.STATUTORY_TIMEFRAME_24WEEKS_SUBMITTED_HEARING_REQUIREMENTS_APPELLANT_EMAIL;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.STATUTORY_TIMEFRAME_24WEEKS_SUBMITTED_HEARING_REQUIREMENTS_APPELLANT_LETTER;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.STATUTORY_TIMEFRAME_24WEEKS_SUBMITTED_HEARING_REQUIREMENTS_HOME_OFFICE_EMAIL;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.STATUTORY_TIMEFRAME_24WEEKS_SUBMITTED_HEARING_REQUIREMENTS_LR_EMAIL;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.STATUTORY_TIMEFRAME_24WEEKS_SUBMITTED_HEARING_REQUIREMENTS_LR_LETTER;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.STATUTORY_TIMEFRAME_24WEEKS_UPLOAD_ADDITIONAL_EVIDENCE_APPELLANT_LETTER;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.utils.Stf24WeeksUtil.STATUTORY_TIMEFRAME_24WEEKS_UPLOAD_ADDITIONAL_EVIDENCE_LR_LETTER;

@Slf4j
@SuppressWarnings("unchecked")
public class StatutoryTimeframe24WeeksNotificationsTest extends SpringBootIntegrationTest implements WithServiceAuthStub,
    WithNotificationEmailStub, WithIdamStub, WithUserDetailsStub, WithDocumentDownloadStub {

    public static final String APPELLANT_MAIL = "appellant@domain.com";
    public static final String APPELLANT_SMS = "07123456789";
    public static final String LR_EMAIL = "legalrep@domain.com";
    private static final String someNotificationId = UUID.randomUUID().toString();

    @MockitoBean
    private GovNotifyNotificationSender notificationSender;

    @MockitoBean
    private DateTimeExtractor dateTimeExtractor;

    @MockitoBean
    private HearingDetailsFinder hearingDetailsFinder;

    @Value("${govnotify.template.caseListed.legalRep.email.nonAda}")
    private String legalRepNon24wListedTemplateId;

    @Value("${govnotify.template.caseListed.legalRep.email.stf24Weeks}")
    private String legalRep24wListedTemplateId;

    @Value("${govnotify.template.caseListed.homeOffice.email.nonAda}")
    private String homeOfficeNon24wListedTemplateId;

    @Value("${govnotify.template.caseListed.homeOffice.email.stf24Weeks}")
    private String homeOffice24wListedTemplateId;

    @Value("${govnotify.template.caseListed.appellant.email}")
    private String appellantCaseListedEmailTemplateId;

    @Value("${govnotify.template.caseListed.appellant.email24Weeks}")
    private String appellantCaseListed24WeeksEmailTemplateId;

    @Value("${govnotify.template.caseListed.legallyReppedAppellant.email}")
    private String lrAppellantCaseListedNon24wTemplateId;

    @Value("${govnotify.template.caseListed.legallyReppedAppellant.stf24Weeks}")
    private String lrAppellantCaseListed24wTemplateId;

    @Value("${govnotify.template.caseListed.appellant.sms}")
    private String appellantCaseListedSmsTemplateId;

    @Value("${govnotify.template.caseListed.appellant.sms24Weeks}")
    private String appellantCaseListedSms24WeeksTemplateId;

    @Value("${govnotify.template.caseListed.legallyReppedAppellant.sms}")
    private String lrAppellantCaseListedNon24wSmsTemplateId;

    @Value("${govnotify.template.caseListed.legallyReppedAppellant.stf24WeeksSms}")
    private String lrAppellantCaseListed24wSmsTemplateId;

    // --- Test data builders / helpers ---
    private enum TestJourneyType {
        AIP_MANUAL, AIP, LR, LR_MANUAL
    }

    private static DocumentWithMetadata generateDocumentWithMetadata(int index, DocumentTag documentTag) {
        String filename = "filename-" + index;
        String url = "http://localhost:8080/dm-store/" + filename;
        String binaryUrl = url + "/binary";
        Document document = new Document(url, binaryUrl, filename);
        return new DocumentWithMetadata(document, "", "", documentTag, "");
    }

    private static AsylumCaseForTest mockCaseData(TestJourneyType testJourneyType,
                                                  boolean inCountry,
                                                  boolean wantsEmail,
                                                  boolean wantsSms,
                                                  boolean is24wCase) {
        List<IdValue<DocumentWithMetadata>> letterBundleDocuments = List.of(
            new IdValue<>("1", generateDocumentWithMetadata(1, DocumentTag.STF_24WEEKS_REMOVAL_DECISION_LETTER_BUNDLE)),
            new IdValue<>("2", generateDocumentWithMetadata(2, DocumentTag.STF_24WEEKS_REMOVAL_DECISION_LETTER_LR_BUNDLE)),
            new IdValue<>("3", generateDocumentWithMetadata(3, DocumentTag.INTERNAL_CASE_LISTED_LETTER_BUNDLE)),
            new IdValue<>("4", generateDocumentWithMetadata(4, DocumentTag.INTERNAL_CASE_LISTED_LR_LETTER_BUNDLE))
        );
        AsylumCaseForTest someCase = anAsylumCase()
            .with(HEARING_CENTRE, HearingCentre.MANCHESTER)
            .with(LIST_CASE_HEARING_CENTRE, HearingCentre.MANCHESTER)
            .with(APPEAL_REFERENCE_NUMBER, "some-appeal-reference-number")
            .with(LEGAL_REPRESENTATIVE_EMAIL_ADDRESS, StatutoryTimeframe24WeeksNotificationsTest.LR_EMAIL)
            .with(CURRENT_CASE_STATE_VISIBLE_TO_HOME_OFFICE_ALL, APPEAL_SUBMITTED)
            .with(CONTACT_PREFERENCE, wantsEmail ? ContactPreference.WANTS_EMAIL : wantsSms ? ContactPreference.WANTS_SMS : null)
            .with(COMPLETE_CASE_REVIEW_DATE, "2002-02-02")
            .with(APPEAL_SUBMISSION_DATE, "2002-02-02")
            .with(TRIBUNAL_RECEIVED_DATE, "2002-02-02")
            .with(HOME_OFFICE_DECISION_DATE, "2002-02-02")
            .with(LETTER_BUNDLE_DOCUMENTS, letterBundleDocuments)
            .with(STF_24W_CURRENT_STATUS_AUTO_GENERATED, is24wCase ? YesOrNo.YES : YesOrNo.NO);

        switch (testJourneyType) {
            case AIP_MANUAL -> {
                someCase.with(IS_ADMIN, YesOrNo.YES)
                    .with(SUBSCRIPTIONS, buildSubscriptions(wantsEmail, wantsSms, StatutoryTimeframe24WeeksNotificationsTest.APPELLANT_MAIL, StatutoryTimeframe24WeeksNotificationsTest.APPELLANT_SMS))
                    .with(APPELLANTS_REPRESENTATION, YesOrNo.YES);
                if (inCountry) {
                    someCase.with(APPELLANT_IN_UK, YesOrNo.YES)
                        .with(AsylumCaseDefinition.APPELLANT_HAS_FIXED_ADDRESS, YesOrNo.YES)
                        .with(AsylumCaseDefinition.APPELLANT_ADDRESS, new AddressUk("l1", "l2", "l3", "pt", "county", "pc", "uk"));
                } else {
                    someCase.with(APPELLANT_IN_UK, YesOrNo.NO)
                        .with(AsylumCaseDefinition.APPELLANT_HAS_FIXED_ADDRESS_ADMIN_J, YesOrNo.YES)
                        .with(AsylumCaseDefinition.ADDRESS_LINE_1_ADMIN_J, "line1")
                        .with(AsylumCaseDefinition.ADDRESS_LINE_2_ADMIN_J, "line2")
                        .with(AsylumCaseDefinition.ADDRESS_LINE_3_ADMIN_J, "line3")
                        .with(AsylumCaseDefinition.ADDRESS_LINE_4_ADMIN_J, "line4")
                        .with(AsylumCaseDefinition.COUNTRY_GOV_UK_OOC_ADMIN_J, new NationalityFieldValue("GB"));
                }

            }
            case AIP -> {
                someCase.with(IS_ADMIN, YesOrNo.NO)
                    .with(SUBSCRIPTIONS, buildSubscriptions(wantsEmail, wantsSms, StatutoryTimeframe24WeeksNotificationsTest.APPELLANT_MAIL, StatutoryTimeframe24WeeksNotificationsTest.APPELLANT_SMS))
                    .with(JOURNEY_TYPE, JourneyType.AIP)
                    .with(APPELLANT_IN_UK, inCountry ? YesOrNo.YES : YesOrNo.NO);
            }
            case LR -> {
                someCase.with(IS_ADMIN, YesOrNo.NO)
                    .with(JOURNEY_TYPE, JourneyType.REP)
                    .with(LEGAL_REP_HAS_ADDRESS, inCountry ? YesOrNo.YES : YesOrNo.NO);
                buildContactPreference(someCase, wantsEmail, wantsSms);
            }
            case LR_MANUAL -> {
                someCase.with(IS_ADMIN, YesOrNo.YES)
                    .with(APPELLANTS_REPRESENTATION, YesOrNo.NO);
                buildContactPreference(someCase, wantsEmail, wantsSms);
                someCase.with(LEGAL_REP_EMAIL, LR_EMAIL);
                if (inCountry) {
                    someCase.with(APPELLANT_IN_UK, YesOrNo.YES)
                        .with(AsylumCaseDefinition.APPELLANT_HAS_FIXED_ADDRESS, YesOrNo.YES)
                        .with(AsylumCaseDefinition.APPELLANT_ADDRESS, new AddressUk("l1", "l2", "l3", "pt", "county", "pc", "uk"));
                    someCase.with(LEGAL_REP_HAS_ADDRESS, YesOrNo.YES)
                        .with(AsylumCaseDefinition.LEGAL_REP_ADDRESS_U_K, new AddressUk("lrl1", "lrl2", "lrl2", "lrpt", "lrcounty", "lrpc", "lruk"));
                } else {
                    someCase.with(LEGAL_REP_HAS_ADDRESS, YesOrNo.NO)
                        .with(AsylumCaseDefinition.OOC_ADDRESS_LINE_1, "line1")
                        .with(AsylumCaseDefinition.OOC_ADDRESS_LINE_2, "line2")
                        .with(AsylumCaseDefinition.OOC_ADDRESS_LINE_3, "line3")
                        .with(AsylumCaseDefinition.OOC_ADDRESS_LINE_4, "line4")
                        .with(AsylumCaseDefinition.OOC_COUNTRY_LINE, "country")
                        .with(AsylumCaseDefinition.OOC_LR_COUNTRY_GOV_UK_ADMIN_J, new NationalityFieldValue("GB"));

                }
            }
            default -> throw new IllegalStateException("Unexpected value: " + testJourneyType);
        }
        return someCase;
    }

    private static void buildContactPreference(AsylumCaseForTest someCase, boolean wantsEmail, boolean wantsSms) {
        if (wantsEmail) {
            someCase
                .with(EMAIL, APPELLANT_MAIL)
                .with(CONTACT_PREFERENCE, ContactPreference.WANTS_EMAIL);
        } else if (wantsSms) {
            someCase
                .with(MOBILE_NUMBER, APPELLANT_SMS)
                .with(CONTACT_PREFERENCE, ContactPreference.WANTS_SMS);
        }
    }

    private static @NotNull Optional<List<IdValue<Subscriber>>> buildSubscriptions(boolean wantsEmail, boolean wantsSms, String appellantEmail, String appellantSms) {
        Subscriber subscriber = new Subscriber(
            SubscriberType.APPELLANT,
            appellantEmail,
            wantsEmail ? YesOrNo.YES : YesOrNo.NO,
            appellantSms,
            wantsSms ? YesOrNo.YES : YesOrNo.NO
        );

        return Optional.of(Collections.singletonList(new IdValue<>("foo", subscriber)));
    }

    // --- Notification assertion helpers to eliminate duplication ---
    private static Optional<List<IdValue<String>>> readNotifications(PreSubmitCallbackResponseForTest response) {
        return response.getData().read(NOTIFICATIONS_SENT);
    }

    private static void assertNotificationsContain(PreSubmitCallbackResponseForTest response, Set<String> expectedIds) {
        List<IdValue<String>> notifications = readNotifications(response).orElse(Collections.emptyList());
        Pattern trailingTimestamp = Pattern.compile("_[0-9]{13}");
        Set<String> actualSet = notifications.stream()
            .map(IdValue::getId)
            .map(id -> trailingTimestamp.matcher(id).replaceAll(""))
            .map(s -> s.replace("1", ""))
            .collect(Collectors.toSet());

        HashSet<String> expectedSet = new HashSet<>(expectedIds);
        HashSet<String> unexpected = new HashSet<>(actualSet);
        if (expectedIds.size() != unexpected.size()) {
            fail("Notification IDs do not match. Expected: " + expectedIds + ", but got: " + actualSet);
        }
        unexpected.removeAll(expectedSet);
        if (!unexpected.isEmpty()) {
            log.error("Actual  : {}    ", actualSet);
            log.error("Expected: {}    ", expectedSet);
            fail("Missed notification ids: " + unexpected);
        }
    }

    private PreSubmitCallbackResponseForTest mockResponse(AsylumCaseForTest caseData, Event event) {
        addServiceAuthStub(server);
        addNotificationEmailStub(server);
        addIdamTokenStub(server);
        addUserInfoStub(server);
        addCaseWorkerUserDetailsStub(server);
        addDocumentDownloadStub(server);

        when(notificationSender.sendEmail(anyString(), anyString(), anyMap(), anyString(), any(Callback.class)))
            .thenReturn(someNotificationId);

        when(notificationSender.sendLetter(anyString(), anyString(), anyMap(), anyString(), any(Callback.class)))
            .thenReturn(someNotificationId);

        when(notificationSender.sendPrecompiledLetter(anyString(), any()))
            .thenReturn(someNotificationId);

        when(notificationSender.sendSms(anyString(), anyString(), anyMap(), anyString(), any(Callback.class)))
            .thenReturn(someNotificationId);

        when(hearingDetailsFinder.getHearingDateTime(Mockito.any(AsylumCase.class))).thenReturn("2002-02-02T12:00:00");
        when(dateTimeExtractor.extractHearingDate(Mockito.anyString())).thenReturn(String.valueOf(LocalDateTime.of(2002, 2, 2, 12, 0)));
        when(dateTimeExtractor.extractHearingTime(Mockito.anyString())).thenReturn("12:00");
        when(hearingDetailsFinder.getHearingCentreAddress(Mockito.any(AsylumCase.class))).thenReturn("Hearing Centre Address");
        when(hearingDetailsFinder.getHearingCentreLocation(Mockito.any(AsylumCase.class))).thenReturn("Hearing Centre Address");

        return aboutToSubmit(callback()
            .event(event)
            .caseDetails(someCaseDetailsWith()
                .state(APPEAL_SUBMITTED)
                .caseData(caseData)));
    }

    private PreSubmitCallbackResponseForTest aboutToSubmit(CallbackForTest.CallbackForTestBuilder callback) {
        try {
            MvcResult response = mockMvc
                .perform(
                    post("/asylum/ccdAboutToSubmit")
                        .header("Authorization", USER_JWT_TOKEN)
                        .header("ServiceAuthorization", SERVICE_JWT_TOKEN)
                        .content(objectMapper.writeValueAsString(callback.build()))
                        .contentType(APPLICATION_JSON_VALUE)
                )
                .andReturn();

            return objectMapper.readValue(
                response.getResponse().getContentAsString(),
                PreSubmitCallbackResponseForTest.class
            );
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    // --- Scenarios ---
    private static Stream<Arguments> remove24wCaseDataPermutations() {
        return Stream.of(
            Arguments.of(TestJourneyType.AIP_MANUAL, false, false, false, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL, "_STF_24WEEKS_REMOVAL_DECISION_LETTER_BUNDLE")),
            Arguments.of(TestJourneyType.AIP_MANUAL, false, true, true, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL, "_STF_24WEEKS_REMOVAL_DECISION_LETTER_BUNDLE")),
            Arguments.of(TestJourneyType.AIP_MANUAL, true, false, false, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL, "_STF_24WEEKS_REMOVAL_DECISION_LETTER_BUNDLE")),
            Arguments.of(TestJourneyType.AIP_MANUAL, true, true, true, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL, "_STF_24WEEKS_REMOVAL_DECISION_LETTER_BUNDLE")),

            Arguments.of(TestJourneyType.AIP, false, false, false, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL)),
            Arguments.of(TestJourneyType.AIP, false, false, true, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_APPELLANT_SMS, REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL)),
            Arguments.of(TestJourneyType.AIP, false, true, false, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_APPELLANT_EMAIL, REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL)),
            Arguments.of(TestJourneyType.AIP, false, true, true, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_APPELLANT_SMS, REMOVE_STATUTORY_TIMEFRAME_24WEEKS_APPELLANT_EMAIL, REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL)),
            Arguments.of(TestJourneyType.AIP, true, false, false, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL)),
            Arguments.of(TestJourneyType.AIP, true, false, true, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_APPELLANT_SMS, REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL)),
            Arguments.of(TestJourneyType.AIP, true, true, false, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_APPELLANT_EMAIL, REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL)),
            Arguments.of(TestJourneyType.AIP, true, true, true, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_APPELLANT_SMS, REMOVE_STATUTORY_TIMEFRAME_24WEEKS_APPELLANT_EMAIL, REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL)),

            Arguments.of(TestJourneyType.LR, false, false, false, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_LEGAL_REP_EMAIL, REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL)),
            Arguments.of(TestJourneyType.LR, false, false, true, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_LEGAL_REP_EMAIL, REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL, REMOVE_STATUTORY_TIMEFRAME_24WEEKS_APPELLANT_SMS)),
            Arguments.of(TestJourneyType.LR, false, true, false, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_LEGAL_REP_EMAIL, REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL, REMOVE_STATUTORY_TIMEFRAME_24WEEKS_APPELLANT_EMAIL)),
            Arguments.of(TestJourneyType.LR, true, false, false, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_LEGAL_REP_EMAIL, REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL)),
            Arguments.of(TestJourneyType.LR, true, false, true, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_LEGAL_REP_EMAIL, REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL, REMOVE_STATUTORY_TIMEFRAME_24WEEKS_APPELLANT_SMS)),
            Arguments.of(TestJourneyType.LR, true, true, false, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_LEGAL_REP_EMAIL, REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL, REMOVE_STATUTORY_TIMEFRAME_24WEEKS_APPELLANT_EMAIL)),

            Arguments.of(TestJourneyType.LR_MANUAL, false, false, false, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL, "_STF_24WEEKS_REMOVAL_DECISION_LETTER_BUNDLE", "_STF_24WEEKS_REMOVAL_DECISION_LETTER_LR_BUNDLE")),
            Arguments.of(TestJourneyType.LR_MANUAL, false, false, true, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL, "_STF_24WEEKS_REMOVAL_DECISION_LETTER_BUNDLE", "_STF_24WEEKS_REMOVAL_DECISION_LETTER_LR_BUNDLE")),
            Arguments.of(TestJourneyType.LR_MANUAL, false, true, false, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL, "_STF_24WEEKS_REMOVAL_DECISION_LETTER_BUNDLE", "_STF_24WEEKS_REMOVAL_DECISION_LETTER_LR_BUNDLE")),
            Arguments.of(TestJourneyType.LR_MANUAL, true, false, false, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL, "_STF_24WEEKS_REMOVAL_DECISION_LETTER_BUNDLE", "_STF_24WEEKS_REMOVAL_DECISION_LETTER_LR_BUNDLE")),
            Arguments.of(TestJourneyType.LR_MANUAL, true, false, true, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL, "_STF_24WEEKS_REMOVAL_DECISION_LETTER_BUNDLE", "_STF_24WEEKS_REMOVAL_DECISION_LETTER_LR_BUNDLE")),
            Arguments.of(TestJourneyType.LR_MANUAL, true, true, false, Set.of(REMOVE_STATUTORY_TIMEFRAME_24WEEKS_HOME_OFFICE_EMAIL, "_STF_24WEEKS_REMOVAL_DECISION_LETTER_BUNDLE", "_STF_24WEEKS_REMOVAL_DECISION_LETTER_LR_BUNDLE"))
        );
    }

    private static Stream<Arguments> completeCaseReviewCaseDataPermutations() {
        return Stream.of(
            Arguments.of(true, TestJourneyType.AIP_MANUAL, false, false, false, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_LETTER)),
            Arguments.of(true, TestJourneyType.AIP_MANUAL, false, true, true, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_LETTER)),
            Arguments.of(true, TestJourneyType.AIP_MANUAL, true, false, false, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_LETTER)),
            Arguments.of(true, TestJourneyType.AIP_MANUAL, true, true, true, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_LETTER)),

            Arguments.of(true, TestJourneyType.AIP, false, false, false, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL)),
            Arguments.of(true, TestJourneyType.AIP, false, false, true, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_SMS)),
            Arguments.of(true, TestJourneyType.AIP, false, true, false, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL)),
            Arguments.of(true, TestJourneyType.AIP, false, true, true, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_SMS)),
            Arguments.of(true, TestJourneyType.AIP, true, false, false, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL)),
            Arguments.of(true, TestJourneyType.AIP, true, false, true, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_SMS)),
            Arguments.of(true, TestJourneyType.AIP, true, true, false, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL)),
            Arguments.of(true, TestJourneyType.AIP, true, true, true, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_SMS)),

            Arguments.of(true, TestJourneyType.LR, false, false, false, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_LEGAL_REP_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL)),
            Arguments.of(true, TestJourneyType.LR, false, false, true, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_LEGAL_REP_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_SMS)),
            Arguments.of(true, TestJourneyType.LR, false, true, false, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_LEGAL_REP_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_LEGAL_REP_COPY_EMAIL)),
            Arguments.of(true, TestJourneyType.LR, true, false, false, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_LEGAL_REP_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL)),
            Arguments.of(true, TestJourneyType.LR, true, false, true, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_LEGAL_REP_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_SMS)),
            Arguments.of(true, TestJourneyType.LR, true, true, false, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_LEGAL_REP_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_LEGAL_REP_COPY_EMAIL)),

            Arguments.of(true, TestJourneyType.LR_MANUAL, false, false, false, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_LEGAL_REP_LETTER)),
            Arguments.of(true, TestJourneyType.LR_MANUAL, false, true, false, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_LEGAL_REP_LETTER)),
            Arguments.of(true, TestJourneyType.LR_MANUAL, false, false, true, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_LEGAL_REP_LETTER)),
            Arguments.of(true, TestJourneyType.LR_MANUAL, true, false, false, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_LEGAL_REP_LETTER, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_LEGAL_REP_COPY_LETTER)),
            Arguments.of(true, TestJourneyType.LR_MANUAL, true, true, false, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_LEGAL_REP_LETTER, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_LEGAL_REP_COPY_LETTER)),
            Arguments.of(true, TestJourneyType.LR_MANUAL, true, false, true, Set.of(STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_HOME_OFFICE_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_LEGAL_REP_LETTER, STATUTORY_TIMEFRAME_24WEEKS_CASE_REVIEW_APPELLANT_LEGAL_REP_COPY_LETTER)),

            Arguments.of(false, TestJourneyType.AIP_MANUAL, true, true, true, Collections.emptySet()),
            Arguments.of(false, TestJourneyType.AIP, true, true, true, Collections.emptySet()),
            Arguments.of(false, TestJourneyType.LR, true, true, true, Collections.emptySet()),
            Arguments.of(false, TestJourneyType.LR_MANUAL, true, true, true, Collections.emptySet())
        );
    }

    // --- Tests ---
    @ParameterizedTest(name = "JourneyType: {0}, inCountry: {1}, wantsEmail: {2}, wantsSms: {3}")
    @MethodSource("remove24wCaseDataPermutations")
    @WithMockUser(authorities = {"caseworker-ia", "tribunal-caseworker"})
    void should_send_24weeks_remove_notifications_correctly(TestJourneyType testJourneyType,
                                                            boolean inCountry,
                                                            boolean wantsEmail,
                                                            boolean wantsSms,
                                                            Set<String> expectedIds) {
        PreSubmitCallbackResponseForTest response = mockResponse(mockCaseData(testJourneyType, inCountry, wantsEmail, wantsSms, true), REMOVE_STATUTORY_TIMEFRAME_24_WEEKS);
        assertNotificationsContain(response, expectedIds);
    }

    void verifyNoLrTemplatesSent() {
        verify(notificationSender, never()).sendEmail(
            eq(legalRep24wListedTemplateId),
            anyString(),
            anyMap(),
            anyString(),
            any(Callback.class)
        );
        verify(notificationSender, never()).sendEmail(
            eq(legalRepNon24wListedTemplateId),
            anyString(),
            anyMap(),
            anyString(),
            any(Callback.class)
        );
    }

    void verifyNoAppellantEmailTemplatesSent() {
        verify(notificationSender, never()).sendEmail(
            eq(appellantCaseListedEmailTemplateId),
            anyString(),
            anyMap(),
            anyString(),
            any(Callback.class)
        );
        verify(notificationSender, never()).sendSms(
            eq(lrAppellantCaseListed24wTemplateId),
            anyString(),
            anyMap(),
            anyString(),
            any(Callback.class)
        );
        verify(notificationSender, never()).sendSms(
            eq(lrAppellantCaseListedNon24wTemplateId),
            anyString(),
            anyMap(),
            anyString(),
            any(Callback.class)
        );
    }

    void verifyNoAppellantSmsTemplatesSent() {
        verify(notificationSender, never()).sendSms(
            eq(appellantCaseListedSmsTemplateId),
            anyString(),
            anyMap(),
            anyString(),
            any(Callback.class)
        );
        verify(notificationSender, never()).sendSms(
            eq(lrAppellantCaseListedNon24wSmsTemplateId),
            anyString(),
            anyMap(),
            anyString(),
            any(Callback.class)
        );
        verify(notificationSender, never()).sendSms(
            eq(lrAppellantCaseListed24wSmsTemplateId),
            anyString(),
            anyMap(),
            anyString(),
            any(Callback.class)
        );
    }

    @ParameterizedTest
    @MethodSource("caseListedTemplatePermutations")
    @WithMockUser(authorities = {"caseworker-ia", "tribunal-caseworker"})
    void should_send_home_office_case_listed_notification_with_correct_template(TestJourneyType journeyType, boolean is24wCase, String legalRepTemplateId, String homeOfficeTemplateId, String appellantTemplateId, String appellantSmsTemplateId, Set<String> letterBundleIds) {
        mockResponse(mockCaseData(journeyType, true, true, true, is24wCase), LIST_CASE);

        if (legalRepTemplateId == null) {
            verifyNoLrTemplatesSent();
        } else {
            verify(notificationSender, times(1)).sendEmail(
                eq(legalRepTemplateId),
                anyString(),
                anyMap(),
                anyString(),
                any(Callback.class)
            );
        }

        verify(notificationSender, times(1)).sendEmail(
            eq(homeOfficeTemplateId),
            anyString(),
            anyMap(),
            anyString(),
            any(Callback.class)
        );

        if (appellantTemplateId == null) {
            verifyNoAppellantEmailTemplatesSent();
        } else {
            verify(notificationSender, times(1)).sendEmail(
                eq(appellantTemplateId),
                anyString(),
                anyMap(),
                anyString(),
                any(Callback.class)
            );
        }

        if (appellantSmsTemplateId == null) {
            verifyNoAppellantSmsTemplatesSent();
        } else {
            verify(notificationSender, times(1)).sendSms(
                eq(appellantSmsTemplateId),
                anyString(),
                anyMap(),
                anyString(),
                any(Callback.class)
            );
        }

        if (letterBundleIds.isEmpty()) {
            verify(notificationSender, never()).sendPrecompiledLetter(any(), any());
        } else {
            verify(notificationSender, times(letterBundleIds.size())).sendPrecompiledLetter(anyString(), any());
            letterBundleIds.forEach(id ->
                verify(notificationSender).sendPrecompiledLetter(contains(id), any()));
        }
    }

    private Stream<Arguments> caseListedTemplatePermutations() {
        return Stream.of(
            Arguments.of(TestJourneyType.AIP, true, null, homeOffice24wListedTemplateId, appellantCaseListed24WeeksEmailTemplateId, appellantCaseListedSms24WeeksTemplateId, Set.of()),
            Arguments.of(TestJourneyType.AIP, false, null, homeOfficeNon24wListedTemplateId, appellantCaseListedEmailTemplateId, appellantCaseListedSmsTemplateId, Set.of()),
            Arguments.of(TestJourneyType.AIP_MANUAL, true, null, homeOffice24wListedTemplateId, null, null, Set.of("_INTERNAL_CASE_LISTED_LETTER_BUNDLE")),
            Arguments.of(TestJourneyType.AIP_MANUAL, false, null, homeOfficeNon24wListedTemplateId, null, null, Set.of("_INTERNAL_CASE_LISTED_LETTER_BUNDLE")),
            Arguments.of(TestJourneyType.LR, true, legalRep24wListedTemplateId, homeOffice24wListedTemplateId, lrAppellantCaseListed24wTemplateId, null, Set.of()),
            Arguments.of(TestJourneyType.LR, false, legalRepNon24wListedTemplateId, homeOfficeNon24wListedTemplateId, lrAppellantCaseListedNon24wTemplateId, null, Set.of()),
            Arguments.of(TestJourneyType.LR_MANUAL, true, null, homeOffice24wListedTemplateId, null, null, Set.of("_INTERNAL_CASE_LISTED_LR_LETTER_BUNDLE", "_INTERNAL_CASE_LISTED_LETTER_BUNDLE")),
            Arguments.of(TestJourneyType.LR_MANUAL, false, null, homeOfficeNon24wListedTemplateId, null, null, Set.of("_INTERNAL_CASE_LISTED_LR_LETTER_BUNDLE", "_INTERNAL_CASE_LISTED_LETTER_BUNDLE"))
        );
    }

    @ParameterizedTest(name = "Is 24w case: {0}, JourneyType: {1}, inCountry: {2}, wantsEmail: {3}, wantsSms: {4}")
    @MethodSource("completeCaseReviewCaseDataPermutations")
    @WithMockUser(authorities = {"caseworker-ia-system"})
    void should_send_complete_case_review_notifications_correctly(boolean is24w,
                                                                  TestJourneyType testJourneyType,
                                                                  boolean inCountry,
                                                                  boolean wantsEmail,
                                                                  boolean wantsSms,
                                                                  Set<String> expectedIds) {
        PreSubmitCallbackResponseForTest response = mockResponse(mockCaseData(testJourneyType, inCountry, wantsEmail, wantsSms, is24w), COMPLETE_CASE_REVIEW);
        assertNotificationsContain(response, expectedIds);
    }

    @ParameterizedTest(name = "Is 24w case: {0}, JourneyType: {1}, inCountry: {2}, wantsEmail: {3}, wantsSms: {4}")
    @MethodSource("reviewHearingRequirementsCaseDataPermutations")
    @WithMockUser(authorities = {"tribunal-caseworker"})
    void should_send_review_hearing_requirements_notifications_correctly(boolean is24w,
                                                                         TestJourneyType testJourneyType,
                                                                         boolean inCountry,
                                                                         boolean wantsEmail,
                                                                         boolean wantsSms,
                                                                         Set<String> expectedIds) {
        PreSubmitCallbackResponseForTest response = mockResponse(mockCaseData(testJourneyType, inCountry, wantsEmail, wantsSms, is24w), REVIEW_HEARING_REQUIREMENTS);
        assertNotificationsContain(response, expectedIds);
    }

    private static Stream<Arguments> reviewHearingRequirementsCaseDataPermutations() {
        return Stream.of(
            Arguments.of(true, TestJourneyType.AIP, true, true, false, Set.of(STATUTORY_TIMEFRAME_24WEEKS_SUBMITTED_HEARING_REQUIREMENTS_APPELLANT_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_SUBMITTED_HEARING_REQUIREMENTS_HOME_OFFICE_EMAIL, "_REVIEW_HEARING_REQUIREMENTS_ADMIN_OFFICER")),
            Arguments.of(true, TestJourneyType.LR, true, true, false, Set.of(STATUTORY_TIMEFRAME_24WEEKS_SUBMITTED_HEARING_REQUIREMENTS_LR_EMAIL, STATUTORY_TIMEFRAME_24WEEKS_SUBMITTED_HEARING_REQUIREMENTS_HOME_OFFICE_EMAIL, "_REVIEW_HEARING_REQUIREMENTS_ADMIN_OFFICER")),
            Arguments.of(true, TestJourneyType.AIP_MANUAL, true, true, false, Set.of(STATUTORY_TIMEFRAME_24WEEKS_SUBMITTED_HEARING_REQUIREMENTS_APPELLANT_LETTER, STATUTORY_TIMEFRAME_24WEEKS_SUBMITTED_HEARING_REQUIREMENTS_HOME_OFFICE_EMAIL, "_REVIEW_HEARING_REQUIREMENTS_ADMIN_OFFICER")),
            Arguments.of(true, TestJourneyType.LR_MANUAL, true, true, false, Set.of(STATUTORY_TIMEFRAME_24WEEKS_SUBMITTED_HEARING_REQUIREMENTS_LR_LETTER, STATUTORY_TIMEFRAME_24WEEKS_SUBMITTED_HEARING_REQUIREMENTS_HOME_OFFICE_EMAIL, "_REVIEW_HEARING_REQUIREMENTS_ADMIN_OFFICER")),

            Arguments.of(false, TestJourneyType.AIP_MANUAL, true, true, true, Set.of("_REVIEW_HEARING_REQUIREMENTS_ADMIN_OFFICER")),
            Arguments.of(false, TestJourneyType.AIP, true, true, true, Set.of("_REVIEW_HEARING_REQUIREMENTS_ADMIN_OFFICER")),
            Arguments.of(false, TestJourneyType.LR, true, true, true, Set.of("_REVIEW_HEARING_REQUIREMENTS_ADMIN_OFFICER")),
            Arguments.of(false, TestJourneyType.LR_MANUAL, true, true, true, Set.of("_REVIEW_HEARING_REQUIREMENTS_ADMIN_OFFICER"))
        );
    }

    @ParameterizedTest(name = "Is 24w case: {0}, JourneyType: {1}, inCountry: {2}, wantsEmail: {3}, wantsSms: {4}")
    @MethodSource("uploadAdditionalEvidenceCaseDataPermutations")
    @WithMockUser(authorities = {"hearing-centre-admin", "caseworker-ia-homeofficepou"})
    void should_send_upload_additional_evidence_notifications_correctly(boolean is24w,
                                                                        TestJourneyType testJourneyType,
                                                                        Set<String> expectedIds) {
        PreSubmitCallbackResponseForTest response = mockResponse(mockCaseData(testJourneyType, true, true, true, is24w), UPLOAD_ADDITIONAL_EVIDENCE);
        assertNotificationsContain(response, expectedIds);
    }

    private static Stream<Arguments> uploadAdditionalEvidenceCaseDataPermutations() {
        return Stream.of(
            Arguments.of(true, TestJourneyType.AIP, Set.of("_UPLOADED_ADDITIONAL_EVIDENCE_AIP_APPELLANT_EMAIL", "_UPLOADED_ADDITIONAL_EVIDENCE_AIP_APPELLANT_SMS", "_UPLOADED_ADDITIONAL_EVIDENCE_HOME_OFFICE")),
            Arguments.of(true, TestJourneyType.AIP_MANUAL, Set.of(STATUTORY_TIMEFRAME_24WEEKS_UPLOAD_ADDITIONAL_EVIDENCE_APPELLANT_LETTER, "_UPLOADED_ADDITIONAL_EVIDENCE_HOME_OFFICE")),
            Arguments.of(true, TestJourneyType.LR, Set.of("_UPLOADED_ADDITIONAL_EVIDENCE_HOME_OFFICE", "_UPLOADED_ADDITIONAL_EVIDENCE_LEGAL_REP_24W")),
            Arguments.of(true, TestJourneyType.LR_MANUAL, Set.of(STATUTORY_TIMEFRAME_24WEEKS_UPLOAD_ADDITIONAL_EVIDENCE_LR_LETTER, "_UPLOADED_ADDITIONAL_EVIDENCE_HOME_OFFICE", "_UPLOADED_ADDITIONAL_EVIDENCE_LEGAL_REP_24W")),

            Arguments.of(false, TestJourneyType.AIP_MANUAL, Set.of("_UPLOADED_ADDITIONAL_EVIDENCE_HOME_OFFICE")),
            Arguments.of(false, TestJourneyType.AIP, Set.of("_UPLOADED_ADDITIONAL_EVIDENCE_AIP_APPELLANT_SMS", "_UPLOADED_ADDITIONAL_EVIDENCE_AIP_APPELLANT_EMAIL", "_UPLOADED_ADDITIONAL_EVIDENCE_HOME_OFFICE")),
            Arguments.of(false, TestJourneyType.LR, Set.of("_UPLOADED_ADDITIONAL_EVIDENCE_HOME_OFFICE")),
            Arguments.of(false, TestJourneyType.LR_MANUAL, Set.of("_UPLOADED_ADDITIONAL_EVIDENCE_HOME_OFFICE"))
        );
    }

    @ParameterizedTest(name = "Is 24w case: {0}, JourneyType: {1}, inCountry: {2}, wantsEmail: {3}, wantsSms: {4}")
    @MethodSource("uploadAdditionalEvidenceAsHoCaseDataPermutations")
    @WithMockUser(authorities = {"hearing-centre-admin", "caseworker-ia-homeofficepou"})
    void should_send_upload_ho_additional_evidence_notifications_correctly(boolean is24w,
                                                                           TestJourneyType testJourneyType,
                                                                           Set<String> expectedIds) {
        PreSubmitCallbackResponseForTest response = mockResponse(mockCaseData(testJourneyType, true, true, true, is24w), UPLOAD_ADDITIONAL_EVIDENCE_HOME_OFFICE);
        assertNotificationsContain(response, expectedIds);
    }

    private static Stream<Arguments> uploadAdditionalEvidenceAsHoCaseDataPermutations() {
        return Stream.of(
            Arguments.of(true, TestJourneyType.AIP, Set.of()),
            Arguments.of(true, TestJourneyType.AIP_MANUAL, Set.of()),
            Arguments.of(true, TestJourneyType.LR, Set.of("_UPLOADED_ADDITIONAL_EVIDENCE_LEGAL_REP")),
            Arguments.of(true, TestJourneyType.LR_MANUAL, Set.of("_UPLOADED_ADDITIONAL_EVIDENCE_LEGAL_REP")),

            Arguments.of(false, TestJourneyType.AIP_MANUAL, Set.of()),
            Arguments.of(false, TestJourneyType.AIP, Set.of()),
            Arguments.of(false, TestJourneyType.LR, Set.of("_UPLOADED_ADDITIONAL_EVIDENCE_LEGAL_REP")),
            Arguments.of(false, TestJourneyType.LR_MANUAL, Set.of("_UPLOADED_ADDITIONAL_EVIDENCE_LEGAL_REP"))
        );
    }
}