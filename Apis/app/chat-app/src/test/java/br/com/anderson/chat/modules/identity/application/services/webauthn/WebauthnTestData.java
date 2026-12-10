package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.PasskeyDeviceData;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.AuthTokensDTO;
import br.com.anderson.chat.modules.identity.application.properties.WebauthnProperties;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity.NewCredential;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorAttachmentEnum;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorTransportEnum;
import br.com.anderson.chat.modules.identity.domain.enums.WebauthnRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnVerifier.VerifiedRegistration;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Shared, deterministic fixtures for the WebAuthn service tests. Every factory returns a fresh
 * instance, so tests can mutate what they receive without leaking state into other tests.
 */
@NullMarked
final class WebauthnTestData {

    static final Instant FIXED_INSTANT = Instant.parse("2026-12-10T12:00:00.123456Z");
    static final OffsetDateTime NOW = OffsetDateTime.ofInstant(FIXED_INSTANT, ZoneOffset.UTC);
    static final OffsetDateTime EARLIER = NOW.minusDays(3);

    static final UUID USER_ID = UUID.fromString("0198f3a2-0000-7000-8000-000000000001");
    static final UUID OTHER_USER_ID = UUID.fromString("0198f3a2-0000-7000-8000-000000000002");
    static final UUID DEVICE_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000d1");
    static final UUID OTHER_DEVICE_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000d2");
    static final UUID PASSKEY_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000a1");
    static final UUID OTHER_PASSKEY_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000a2");
    static final UUID CEREMONY_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000c1");
    static final UUID AAGUID = UUID.fromString("adce0002-35bc-c60a-648b-0b25f1f05503");

    static final String EMAIL = "alice@yggdrasil.dev";
    static final String PHONE = "+5586999999999";
    static final String DISPLAY_NAME = "Alice";
    static final String LABEL = "MacBook";
    static final String CREDENTIAL_JSON = "{\"id\":\"AwMDAwMDAwMDAwMDAwMDAw\",\"type\":\"public-key\"}";
    static final String ATTESTATION_FORMAT = "packed";

    static final Duration CEREMONY_TTL = Duration.ofMinutes(5);
    static final Duration TIMEOUT = Duration.ofSeconds(60);
    static final int MAX_PASSKEYS = 3;

    private WebauthnTestData() {
    }

    static byte[] bytes(int length, int seed) {
        byte[] value = new byte[length];
        Arrays.fill(value, (byte) seed);
        return value;
    }

    static byte[] challenge() {
        return bytes(32, 7);
    }

    static byte[] userHandle() {
        return bytes(32, 9);
    }

    static byte[] credentialId() {
        return bytes(32, 3);
    }

    static WebauthnProperties properties() {
        return properties(false);
    }

    static WebauthnProperties properties(boolean userVerificationRequired) {
        return new WebauthnProperties(
                "localhost",
                "Yggdrasil",
                Set.of("http://localhost:3000"),
                CEREMONY_TTL,
                TIMEOUT,
                MAX_PASSKEYS,
                userVerificationRequired);
    }

    // ---------------------------------------------------------------------------------
    // Users
    // ---------------------------------------------------------------------------------

    static UserEntity user() {
        return UserEntity.register(USER_ID, null, EMAIL, DISPLAY_NAME, EARLIER).requireData();
    }

    static UserEntity phoneOnlyUser() {
        return UserEntity.register(USER_ID, PHONE, null, DISPLAY_NAME, EARLIER).requireData();
    }

    static UserEntity userWithHandle() {
        UserEntity user = user();
        if (user.assignWebauthnUserHandle(userHandle(), EARLIER).isFailure()) {
            throw new IllegalStateException("could not assign the user handle in test data");
        }
        return user;
    }

    static UserEntity deletedUser() {
        UserEntity user = userWithHandle();
        if (user.delete(EARLIER).isFailure()) {
            throw new IllegalStateException("could not delete the user in test data");
        }
        return user;
    }

    // ---------------------------------------------------------------------------------
    // Devices
    // ---------------------------------------------------------------------------------

    static DeviceEntity device() {
        return device(DEVICE_ID, USER_ID);
    }

    static DeviceEntity device(UUID deviceId, UUID userId) {
        return DeviceEntity.register(deviceId, userId, DevicePlatformEnum.ANDROID, "Pixel", "1.0.0", EARLIER)
                .requireData();
    }

    static PasskeyDeviceData deviceData(@Nullable UUID deviceId, @Nullable String appVersion) {
        return new PasskeyDeviceData(
                Optional.ofNullable(deviceId),
                DevicePlatformEnum.ANDROID,
                Optional.of("Pixel 9"),
                Optional.ofNullable(appVersion));
    }

    static PasskeyDeviceData newDeviceData() {
        return deviceData(null, "2.0.0");
    }

    // ---------------------------------------------------------------------------------
    // Credentials
    // ---------------------------------------------------------------------------------

    static VerifiedRegistration verifiedRegistration() {
        return verifiedRegistration(credentialId());
    }

    static VerifiedRegistration verifiedRegistration(byte[] credentialId) {
        return new VerifiedRegistration(
                credentialId,
                bytes(77, 5),
                0L,
                AAGUID,
                ATTESTATION_FORMAT,
                bytes(120, 11),
                bytes(90, 13),
                EnumSet.of(AuthenticatorTransportEnum.INTERNAL, AuthenticatorTransportEnum.HYBRID),
                true,
                true,
                true);
    }

    static NewCredential newCredential(long signCount, boolean backupEligible, boolean withAttestation) {
        return new NewCredential(
                credentialId(),
                bytes(77, 5),
                signCount,
                AAGUID,
                ATTESTATION_FORMAT,
                withAttestation ? bytes(120, 11) : null,
                withAttestation ? bytes(90, 13) : null,
                EnumSet.of(AuthenticatorTransportEnum.INTERNAL, AuthenticatorTransportEnum.USB),
                AuthenticatorAttachmentEnum.PLATFORM,
                true,
                DEVICE_ID,
                false,
                backupEligible,
                false);
    }

    static WebauthnCredentialEntity passkey() {
        return passkey(PASSKEY_ID, USER_ID);
    }

    static WebauthnCredentialEntity passkey(UUID passkeyId, UUID userId) {
        return passkey(passkeyId, userId, newCredential(5L, true, true));
    }

    static WebauthnCredentialEntity passkey(UUID passkeyId, UUID userId, NewCredential data) {
        return WebauthnCredentialEntity.register(passkeyId, userId, data, LABEL, EARLIER).requireData();
    }

    static WebauthnCredentialEntity removedPasskey() {
        WebauthnCredentialEntity passkey = passkey();
        passkey.remove(WebauthnRevokedReasonEnum.USER_REMOVED, EARLIER);
        return passkey;
    }

    // ---------------------------------------------------------------------------------
    // Sessions
    // ---------------------------------------------------------------------------------

    static AuthTokensDTO tokens() {
        return AuthTokensDTO.bearer("access.jwt", NOW.plusMinutes(15), "refresh-token", NOW.plusDays(30));
    }
}
