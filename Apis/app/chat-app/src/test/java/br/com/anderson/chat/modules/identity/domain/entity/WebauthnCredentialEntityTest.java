package br.com.anderson.chat.modules.identity.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.UUID;

import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity.NewCredential;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity.SignCountStatus;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorAttachmentEnum;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorTransportEnum;
import br.com.anderson.chat.modules.identity.domain.enums.WebauthnRevokedReasonEnum;
import br.com.anderson.chat.shared.result.Result;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class WebauthnCredentialEntityTest {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-0000000000c1");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID DEVICE_ID = UUID.fromString("00000000-0000-0000-0000-0000000000d1");
    private static final UUID OTHER_DEVICE_ID = UUID.fromString("00000000-0000-0000-0000-0000000000d2");
    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime T1 = T0.plusMinutes(5);

    private static byte[] bytes(int size, int value) {
        byte[] array = new byte[size];
        Arrays.fill(array, (byte) value);
        return array;
    }

    private static NewCredential data(long signCount, boolean backupEligible, boolean backupState) {
        return new NewCredential(
                bytes(32, 1),
                bytes(77, 2),
                signCount,
                new UUID(0L, 0L),
                "none",
                null,
                null,
                EnumSet.of(AuthenticatorTransportEnum.HYBRID, AuthenticatorTransportEnum.INTERNAL),
                AuthenticatorAttachmentEnum.PLATFORM,
                true,
                DEVICE_ID,
                true,
                backupEligible,
                backupState);
    }

    private static NewCredential technicalData(byte[] credentialId,
                                               byte[] publicKeyCose,
                                               boolean userVerified,
                                               boolean backupEligible,
                                               boolean backupState,
                                               @Nullable AuthenticatorAttachmentEnum attachment,
                                               @Nullable Boolean discoverable,
                                               @Nullable UUID registeredDeviceId) {
        return new NewCredential(credentialId, publicKeyCose, 0, null, null, null, null,
                EnumSet.noneOf(AuthenticatorTransportEnum.class), attachment, discoverable, registeredDeviceId,
                userVerified, backupEligible, backupState);
    }

    private static WebauthnCredentialEntity credential(long signCount) {
        return WebauthnCredentialEntity.register(ID, USER_ID, data(signCount, false, false), "YubiKey", T0).requireData();
    }

    private static WebauthnCredentialEntity syncedPasskey() {
        return WebauthnCredentialEntity.register(ID, USER_ID, data(0, true, true), "iPhone", T0).requireData();
    }

    @Nested
    class Registration {

        @Test
        void registersWithTheVerifiedData() {
            WebauthnCredentialEntity credential = credential(5);

            assertThat(credential.getUserId()).isEqualTo(USER_ID);
            assertThat(credential.getCredentialId()).isEqualTo(bytes(32, 1));
            assertThat(credential.getSignCount()).isEqualTo(5);
            assertThat(credential.isUvInitialized()).isTrue();
            assertThat(credential.getLabel()).isEqualTo("YubiKey");
            assertThat(credential.getTransports())
                    .containsExactlyInAnyOrder(AuthenticatorTransportEnum.HYBRID, AuthenticatorTransportEnum.INTERNAL);
            assertThat(credential.getVersion()).isZero();
            assertThat(credential.isActive()).isTrue();
            assertThat(credential.belongsTo(USER_ID)).isTrue();
            assertThat(credential.getRevokedReason()).isNull();
        }

        @Test
        void keepsTheAuthenticatorMetadata() {
            WebauthnCredentialEntity credential = credential(0);

            assertThat(credential.getRegisteredDeviceId()).isEqualTo(DEVICE_ID);
            assertThat(credential.getAuthenticatorAttachment()).isEqualTo(AuthenticatorAttachmentEnum.PLATFORM);
            assertThat(credential.getDiscoverable()).isTrue();
            assertThat(credential.isDiscoverable()).isTrue();
            assertThat(credential.isPlatformAuthenticator()).isTrue();
        }

        @Test
        void unknownMetadataStaysNull() {
            WebauthnCredentialEntity credential = WebauthnCredentialEntity.register(ID, USER_ID,
                    technicalData(bytes(32, 1), bytes(77, 2), true, false, false, null, null, null),
                    null, T0).requireData();

            assertThat(credential.getRegisteredDeviceId()).isNull();
            assertThat(credential.getAuthenticatorAttachment()).isNull();
            assertThat(credential.getDiscoverable()).isNull();
            assertThat(credential.isDiscoverable()).isFalse();
            assertThat(credential.isPlatformAuthenticator()).isFalse();
        }

        @Test
        void crossPlatformIsNotAPlatformAuthenticator() {
            WebauthnCredentialEntity credential = WebauthnCredentialEntity.register(ID, USER_ID,
                    technicalData(bytes(32, 1), bytes(77, 2), true, false, false,
                            AuthenticatorAttachmentEnum.CROSS_PLATFORM, false, null),
                    "YubiKey", T0).requireData();

            assertThat(credential.isPlatformAuthenticator()).isFalse();
            assertThat(credential.isDiscoverable()).isFalse();
        }

        @Test
        void longLabelIsAValidationError() {
            Result<WebauthnCredentialEntity> result =
                    WebauthnCredentialEntity.register(ID, USER_ID, data(0, false, false), "x".repeat(65), T0);

            assertThat(result.getValidationErrors()).containsKey("label");
        }

        @Test
        void invalidTechnicalDataThrows() {
            NewCredential shortId = technicalData(bytes(8, 1), bytes(77, 2), false, false, false, null, null, null);
            NewCredential emptyKey = technicalData(bytes(32, 1), new byte[0], false, false, false, null, null, null);

            assertThatThrownBy(() -> WebauthnCredentialEntity.register(ID, USER_ID, shortId, null, T0))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> WebauthnCredentialEntity.register(ID, USER_ID, emptyKey, null, T0))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void backupStateWithoutBackupEligibleThrows() {
            NewCredential inconsistent = technicalData(bytes(32, 1), bytes(77, 2), true, false, true, null, null, null);

            assertThatThrownBy(() -> WebauthnCredentialEntity.register(ID, USER_ID, inconsistent, null, T0))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("backupEligible");
        }

        @Test
        void zeroAaguidIsUnknown() {
            assertThat(credential(0).hasKnownAaguid()).isFalse();
        }

        @Test
        void arraysAndTransportsAreCopied() {
            WebauthnCredentialEntity credential = credential(0);

            credential.getCredentialId()[0] = 9;
            credential.getPublicKeyCose()[0] = 9;
            credential.getTransports().clear();

            assertThat(credential.getCredentialId()).isEqualTo(bytes(32, 1));
            assertThat(credential.getPublicKeyCose()).isEqualTo(bytes(77, 2));
            assertThat(credential.getTransports()).hasSize(2);
        }
    }

    @Nested
    class RegisteredDevice {

        @Test
        void knowsTheDeviceWhereItWasRegistered() {
            WebauthnCredentialEntity credential = credential(0);

            assertThat(credential.wasRegisteredOn(DEVICE_ID)).isTrue();
            assertThat(credential.wasRegisteredOn(OTHER_DEVICE_ID)).isFalse();
        }

        @Test
        void withoutADeviceItWasRegisteredOnNone() {
            WebauthnCredentialEntity credential = WebauthnCredentialEntity.register(ID, USER_ID,
                    technicalData(bytes(32, 1), bytes(77, 2), true, false, false, null, null, null),
                    null, T0).requireData();

            assertThat(credential.wasRegisteredOn(DEVICE_ID)).isFalse();
        }
    }

    @Nested
    class SignCount {

        @Test
        void advancingCounterIsOk() {
            WebauthnCredentialEntity credential = credential(5);

            Result<SignCountStatus> result = credential.recordAssertion(6, true, false, false, T1);

            assertThat(result.requireData()).isEqualTo(SignCountStatus.OK);
            assertThat(credential.getSignCount()).isEqualTo(6);
            assertThat(credential.getLastUsedAt()).isEqualTo(T1);
        }

        @Test
        void zeroWithZeroMeansAnAuthenticatorWithoutCounter() {
            WebauthnCredentialEntity passkey = syncedPasskey();

            Result<SignCountStatus> result = passkey.recordAssertion(0, true, true, true, T1);

            assertThat(result.requireData()).isEqualTo(SignCountStatus.NOT_SUPPORTED);
            assertThat(passkey.getSignCount()).isZero();
        }

        @Test
        void equalOrLowerCounterSuggestsAClone() {
            WebauthnCredentialEntity credential = credential(5);

            assertThat(credential.evaluateSignCount(5)).isEqualTo(SignCountStatus.CLONE_SUSPECTED);
            assertThat(credential.evaluateSignCount(3)).isEqualTo(SignCountStatus.CLONE_SUSPECTED);

            Result<SignCountStatus> result = credential.recordAssertion(3, true, false, false, T1);

            assertThat(result.getStatus()).isEqualTo(401);
            assertThat(credential.getSignCount()).isEqualTo(5);
            assertThat(credential.getLastUsedAt()).isNull();
        }

        @Test
        void counterBackToZeroAfterUseSuggestsAClone() {
            assertThat(credential(5).evaluateSignCount(0)).isEqualTo(SignCountStatus.CLONE_SUSPECTED);
        }
    }

    @Nested
    class BackupAndUvFlags {

        @Test
        void backupEligibleCannotChange() {
            WebauthnCredentialEntity credential = credential(0);

            assertThat(credential.recordAssertion(1, true, true, false, T1).getStatus()).isEqualTo(401);
        }

        @Test
        void backupStateWithoutBackupEligibleIsRejectedOnLogin() {
            WebauthnCredentialEntity credential = credential(0);

            Result<SignCountStatus> result = credential.recordAssertion(1, true, false, true, T1);

            assertThat(result.getStatus()).isEqualTo(401);
            assertThat(credential.isBackupState()).isFalse();
            assertThat(credential.getSignCount()).isZero();
            assertThat(credential.getLastUsedAt()).isNull();
        }

        @Test
        void backupStateCanChange() {
            WebauthnCredentialEntity credential =
                    WebauthnCredentialEntity.register(ID, USER_ID, data(0, true, false), null, T0).requireData();

            credential.recordAssertion(0, true, true, true, T1);

            assertThat(credential.isSynced()).isTrue();
        }

        @Test
        void uvInitializedNeverGoesBackToFalse() {
            NewCredential withoutUv = technicalData(bytes(32, 1), bytes(77, 2), false, false, false, null, null, null);
            WebauthnCredentialEntity credential = WebauthnCredentialEntity.register(ID, USER_ID, withoutUv, null, T0).requireData();

            assertThat(credential.isUvInitialized()).isFalse();
            credential.recordAssertion(1, true, false, false, T1);
            assertThat(credential.isUvInitialized()).isTrue();
            credential.recordAssertion(2, false, false, false, T1.plusMinutes(1));
            assertThat(credential.isUvInitialized()).isTrue();
        }

        @Test
        void loginDoesNotChangeUpdatedAtOrVersion() {
            WebauthnCredentialEntity credential = credential(0);

            credential.recordAssertion(1, true, false, false, T1);

            assertThat(credential.getUpdatedAt()).isEqualTo(T0);
            assertThat(credential.getVersion()).isZero();
        }
    }

    @Nested
    class Management {

        @Test
        void renamesAndClearsTheLabel() {
            WebauthnCredentialEntity credential = credential(0);

            assertThat(credential.rename(" Notebook ", T1).isSuccess()).isTrue();
            assertThat(credential.getLabel()).isEqualTo("Notebook");
            assertThat(credential.getUpdatedAt()).isEqualTo(T1);

            credential.rename("  ", T1);
            assertThat(credential.getLabel()).isNull();
        }

        @Test
        void removeStoresTheReason() {
            WebauthnCredentialEntity credential = credential(0);

            credential.remove(WebauthnRevokedReasonEnum.USER_REMOVED, T1);

            assertThat(credential.isActive()).isFalse();
            assertThat(credential.getDeletedAt()).isEqualTo(T1);
            assertThat(credential.getRevokedReason()).isEqualTo(WebauthnRevokedReasonEnum.USER_REMOVED);
        }

        @Test
        void removeIsIdempotentAndKeepsTheFirstReason() {
            WebauthnCredentialEntity credential = credential(0);

            credential.remove(WebauthnRevokedReasonEnum.USER_REMOVED, T1);
            credential.remove(WebauthnRevokedReasonEnum.COMPROMISED, T1.plusMinutes(1));

            assertThat(credential.getDeletedAt()).isEqualTo(T1);
            assertThat(credential.getRevokedReason()).isEqualTo(WebauthnRevokedReasonEnum.USER_REMOVED);
        }

        @Test
        void removeRequiresAReason() {
            WebauthnCredentialEntity credential = credential(0);

            assertThatThrownBy(() -> credential.remove(null, T1)).isInstanceOf(NullPointerException.class);
            assertThat(credential.isActive()).isTrue();
        }

        @Test
        void removedPasskeyCannotLoginOrBeRenamed() {
            WebauthnCredentialEntity credential = credential(0);
            credential.remove(WebauthnRevokedReasonEnum.ADMIN, T1);

            assertThat(credential.recordAssertion(1, true, false, false, T1).getStatus()).isEqualTo(401);
            assertThat(credential.rename("Other", T1).getStatus()).isEqualTo(404);
        }
    }

    @Nested
    class Enums {

        @Test
        void onlyCompromisedIsASecurityIncident() {
            assertThat(WebauthnRevokedReasonEnum.COMPROMISED.isSecurityIncident()).isTrue();
            assertThat(WebauthnRevokedReasonEnum.USER_REMOVED.isSecurityIncident()).isFalse();
            assertThat(WebauthnRevokedReasonEnum.ADMIN.isSecurityIncident()).isFalse();
            assertThat(WebauthnRevokedReasonEnum.ACCOUNT_DELETED.isSecurityIncident()).isFalse();
        }

        @Test
        void revokedReasonRoundTripsThroughTheDatabaseValue() {
            for (WebauthnRevokedReasonEnum reason : WebauthnRevokedReasonEnum.values()) {
                assertThat(WebauthnRevokedReasonEnum.fromDbValue(reason.dbValue())).isEqualTo(reason);
            }
            assertThat(WebauthnRevokedReasonEnum.fromDbValueOrNull(null)).isNull();
            assertThatThrownBy(() -> WebauthnRevokedReasonEnum.fromDbValue("LOGOUT"))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void attachmentUsesTheWebauthnValues() {
            assertThat(AuthenticatorAttachmentEnum.PLATFORM.dbValue()).isEqualTo("platform");
            assertThat(AuthenticatorAttachmentEnum.CROSS_PLATFORM.dbValue()).isEqualTo("cross-platform");
        }

        @Test
        void attachmentRoundTripsThroughTheDatabaseValue() {
            for (AuthenticatorAttachmentEnum attachment : AuthenticatorAttachmentEnum.values()) {
                assertThat(AuthenticatorAttachmentEnum.fromDbValue(attachment.dbValue())).isEqualTo(attachment);
            }
            assertThat(AuthenticatorAttachmentEnum.fromDbValueOrNull(null)).isNull();
            assertThatThrownBy(() -> AuthenticatorAttachmentEnum.fromDbValue("CROSS_PLATFORM"))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void toStringDoesNotExposeKeys() {
        String text = credential(0).toString();

        assertThat(text).doesNotContain("publicKeyCose", "credentialId=");
    }
}