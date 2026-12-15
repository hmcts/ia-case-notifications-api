package uk.gov.hmcts.reform.iacasenotificationsapi.infrastructure.config;

import static java.util.Collections.emptyList;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.BDDMockito.given;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.APPEAL_TYPE;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.IS_ADMIN;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.IS_REMISSIONS_ENABLED;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.JOURNEY_TYPE;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.REMISSION_OPTION;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCaseDefinition.REMISSION_TYPE;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.Event.SUBMIT_APPEAL;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.callback.PreSubmitCallbackStage.ABOUT_TO_START;
import static uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.callback.PreSubmitCallbackStage.ABOUT_TO_SUBMIT;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AppealType;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.AsylumCase;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.JourneyType;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.RemissionOption;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.RemissionType;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.CaseDetails;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.Event;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.State;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.callback.Callback;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.entities.ccd.field.YesOrNo;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.handlers.PreSubmitCallbackHandler;
import uk.gov.hmcts.reform.iacasenotificationsapi.domain.service.NotificationGenerator;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SubmitAppealPendingPaymentAipAndInternalNotificationHandlerTest {

    @Mock
    private Callback<AsylumCase> callback;

    @Mock
    private CaseDetails<AsylumCase> caseDetails;

    @Mock
    private AsylumCase asylumCase;

    private NotificationHandlerConfiguration configuration;
    private List<NotificationGenerator> notificationGenerators;
    private PreSubmitCallbackHandler<AsylumCase> handler;

    @BeforeEach
    void setUp() {
        configuration = new NotificationHandlerConfiguration();
        notificationGenerators = emptyList();
        handler = configuration.submitAppealPendingPaymentAipAndInternalNotificationHandler(notificationGenerators);

        given(callback.getCaseDetails()).willReturn(caseDetails);
        given(caseDetails.getCaseData()).willReturn(asylumCase);
        given(callback.getEvent()).willReturn(SUBMIT_APPEAL);
    }

    @Nested
    @DisplayName("Tests for AIP journey with EA/HU/EU appeal types")
    class AipJourneyEaHuEuAppealTests {

        @ParameterizedTest
        @EnumSource(value = AppealType.class, names = {"EA", "HU", "EU"})
        void should_handle_aip_journey_with_ea_hu_eu_appeal_type_and_no_remission(AppealType appealType) {
            given(asylumCase.read(JOURNEY_TYPE, JourneyType.class)).willReturn(Optional.of(JourneyType.AIP));
            given(asylumCase.read(APPEAL_TYPE, AppealType.class)).willReturn(Optional.of(appealType));
            given(asylumCase.read(REMISSION_OPTION, RemissionOption.class)).willReturn(Optional.of(RemissionOption.NO_REMISSION));

            assertTrue(handler.canHandle(ABOUT_TO_SUBMIT, callback));
        }

        @ParameterizedTest
        @EnumSource(value = AppealType.class, names = {"PA", "DC", "RP", "AG"})
        void should_not_handle_aip_journey_with_non_ea_hu_eu_appeal_type(AppealType appealType) {
            given(asylumCase.read(JOURNEY_TYPE, JourneyType.class)).willReturn(Optional.of(JourneyType.AIP));
            given(asylumCase.read(APPEAL_TYPE, AppealType.class)).willReturn(Optional.of(appealType));
            given(asylumCase.read(REMISSION_OPTION, RemissionOption.class)).willReturn(Optional.of(RemissionOption.NO_REMISSION));
            given(asylumCase.read(IS_ADMIN, YesOrNo.class)).willReturn(Optional.of(YesOrNo.NO));

            assertFalse(handler.canHandle(ABOUT_TO_SUBMIT, callback));
        }

        @ParameterizedTest
        @EnumSource(value = RemissionOption.class, names = {"NO_REMISSION"}, mode = EnumSource.Mode.EXCLUDE)
        void should_not_handle_aip_journey_with_ea_appeal_when_remission_exists(RemissionOption remissionOption) {
            given(asylumCase.read(JOURNEY_TYPE, JourneyType.class)).willReturn(Optional.of(JourneyType.AIP));
            given(asylumCase.read(APPEAL_TYPE, AppealType.class)).willReturn(Optional.of(AppealType.EA));
            given(asylumCase.read(REMISSION_OPTION, RemissionOption.class)).willReturn(Optional.of(remissionOption));
            given(asylumCase.read(IS_ADMIN, YesOrNo.class)).willReturn(Optional.of(YesOrNo.NO));

            assertFalse(handler.canHandle(ABOUT_TO_SUBMIT, callback));
        }
    }

    @Nested
    @DisplayName("Tests for internal case with payment pending")
    class InternalCasePaymentPendingTests {

        @ParameterizedTest
        @EnumSource(value = AppealType.class, names = {"EA", "HU", "EU"})
        void should_handle_internal_case_with_pending_payment_for_ea_hu_eu_appeal(AppealType appealType) {
            given(asylumCase.read(IS_ADMIN, YesOrNo.class)).willReturn(Optional.of(YesOrNo.YES));
            given(asylumCase.read(APPEAL_TYPE, AppealType.class)).willReturn(Optional.of(appealType));
            given(asylumCase.read(REMISSION_TYPE, RemissionType.class)).willReturn(Optional.of(RemissionType.NO_REMISSION));
            given(caseDetails.getState()).willReturn(State.PENDING_PAYMENT);

            assertTrue(handler.canHandle(ABOUT_TO_SUBMIT, callback));
        }

        @Test
        void should_handle_internal_case_with_pending_payment_and_remission() {
            given(asylumCase.read(IS_ADMIN, YesOrNo.class)).willReturn(Optional.of(YesOrNo.YES));
            given(asylumCase.read(APPEAL_TYPE, AppealType.class)).willReturn(Optional.of(AppealType.EA));
            given(asylumCase.read(IS_REMISSIONS_ENABLED, YesOrNo.class)).willReturn(Optional.of(YesOrNo.YES));
            given(asylumCase.read(REMISSION_TYPE, RemissionType.class)).willReturn(Optional.of(RemissionType.HO_WAIVER_REMISSION));
            given(caseDetails.getState()).willReturn(State.PENDING_PAYMENT);

            assertTrue(handler.canHandle(ABOUT_TO_SUBMIT, callback));
        }

        @Test
        void should_not_handle_internal_case_when_not_pending_payment_state() {
            given(asylumCase.read(IS_ADMIN, YesOrNo.class)).willReturn(Optional.of(YesOrNo.YES));
            given(asylumCase.read(APPEAL_TYPE, AppealType.class)).willReturn(Optional.of(AppealType.EA));
            given(asylumCase.read(REMISSION_TYPE, RemissionType.class)).willReturn(Optional.of(RemissionType.NO_REMISSION));
            given(caseDetails.getState()).willReturn(State.APPEAL_SUBMITTED);
            given(asylumCase.read(JOURNEY_TYPE, JourneyType.class)).willReturn(Optional.empty());

            assertFalse(handler.canHandle(ABOUT_TO_SUBMIT, callback));
        }
    }

    @Nested
    @DisplayName("Tests for non-matching scenarios")
    class NonMatchingScenariosTests {

        @Test
        void should_not_handle_rep_journey() {
            given(asylumCase.read(JOURNEY_TYPE, JourneyType.class)).willReturn(Optional.of(JourneyType.REP));
            given(asylumCase.read(IS_ADMIN, YesOrNo.class)).willReturn(Optional.of(YesOrNo.NO));

            assertFalse(handler.canHandle(ABOUT_TO_SUBMIT, callback));
        }

        @ParameterizedTest
        @EnumSource(value = Event.class, names = {"SUBMIT_APPEAL"}, mode = EnumSource.Mode.EXCLUDE)
        void should_not_handle_other_events(Event event) {
            given(callback.getEvent()).willReturn(event);

            assertFalse(handler.canHandle(ABOUT_TO_SUBMIT, callback));
        }

        @Test
        void should_not_handle_about_to_start_stage() {
            given(asylumCase.read(JOURNEY_TYPE, JourneyType.class)).willReturn(Optional.of(JourneyType.AIP));
            given(asylumCase.read(APPEAL_TYPE, AppealType.class)).willReturn(Optional.of(AppealType.EA));
            given(asylumCase.read(REMISSION_OPTION, RemissionOption.class)).willReturn(Optional.of(RemissionOption.NO_REMISSION));

            assertFalse(handler.canHandle(ABOUT_TO_START, callback));
        }

        @Test
        void should_not_handle_aip_journey_with_pa_appeal_type() {
            given(asylumCase.read(JOURNEY_TYPE, JourneyType.class)).willReturn(Optional.of(JourneyType.AIP));
            given(asylumCase.read(APPEAL_TYPE, AppealType.class)).willReturn(Optional.of(AppealType.PA));
            given(asylumCase.read(REMISSION_OPTION, RemissionOption.class)).willReturn(Optional.of(RemissionOption.NO_REMISSION));
            given(asylumCase.read(IS_ADMIN, YesOrNo.class)).willReturn(Optional.of(YesOrNo.NO));

            assertFalse(handler.canHandle(ABOUT_TO_SUBMIT, callback));
        }

        @Test
        void should_not_handle_aip_journey_with_dc_appeal_type() {
            given(asylumCase.read(JOURNEY_TYPE, JourneyType.class)).willReturn(Optional.of(JourneyType.AIP));
            given(asylumCase.read(APPEAL_TYPE, AppealType.class)).willReturn(Optional.of(AppealType.DC));
            given(asylumCase.read(REMISSION_OPTION, RemissionOption.class)).willReturn(Optional.of(RemissionOption.NO_REMISSION));
            given(asylumCase.read(IS_ADMIN, YesOrNo.class)).willReturn(Optional.of(YesOrNo.NO));

            assertFalse(handler.canHandle(ABOUT_TO_SUBMIT, callback));
        }

        @Test
        void should_not_handle_aip_journey_with_rp_appeal_type() {
            given(asylumCase.read(JOURNEY_TYPE, JourneyType.class)).willReturn(Optional.of(JourneyType.AIP));
            given(asylumCase.read(APPEAL_TYPE, AppealType.class)).willReturn(Optional.of(AppealType.RP));
            given(asylumCase.read(REMISSION_OPTION, RemissionOption.class)).willReturn(Optional.of(RemissionOption.NO_REMISSION));
            given(asylumCase.read(IS_ADMIN, YesOrNo.class)).willReturn(Optional.of(YesOrNo.NO));

            assertFalse(handler.canHandle(ABOUT_TO_SUBMIT, callback));
        }
    }
}