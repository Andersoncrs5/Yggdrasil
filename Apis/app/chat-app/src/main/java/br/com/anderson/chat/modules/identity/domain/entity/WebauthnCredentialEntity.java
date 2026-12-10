package br.com.anderson.chat.modules.identity.domain.entity;

import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorAttachmentEnum;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorTransportEnum;
import br.com.anderson.chat.modules.identity.domain.enums.WebauthnRevokedReasonEnum;
import br.com.anderson.chat.shared.bases.entity.BaseEntity;
import br.com.anderson.chat.shared.result.Result;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Getter
@SuperBuilder
public class WebauthnCredentialEntity extends BaseEntity {

    public static final int CREDENTIAL_ID_MIN_BYTES = 16;
    public static final int CREDENTIAL_ID_MAX_BYTES = 1023;
    public static final int LABEL_MAX_LENGTH = 64;
    public static final int ATTESTATION_FORMAT_MAX_LENGTH = 32;

    private static final UUID ZERO_AAGUID = new UUID(0L, 0L);

    public enum SignCountStatus {
        OK,
        NOT_SUPPORTED,
        CLONE_SUSPECTED
    }

    public record NewCredential(
            byte[] credentialId,
            byte[] publicKeyCose,
            long signCount,
            @Nullable UUID aaguid,
            @Nullable String attestationFormat,
            byte @Nullable [] attestationObject,
            byte @Nullable [] attestationClientDataJson,
            Set<AuthenticatorTransportEnum> transports,
            @Nullable AuthenticatorAttachmentEnum authenticatorAttachment,
            @Nullable Boolean discoverable,
            @Nullable UUID registeredDeviceId,
            boolean userVerified,
            boolean backupEligible,
            boolean backupState) {

        public NewCredential {
            Objects.requireNonNull(credentialId, "credentialId");
            Objects.requireNonNull(publicKeyCose, "publicKeyCose");
            Objects.requireNonNull(transports, "transports");
        }
    }

    private UUID userId;
    private @Nullable UUID registeredDeviceId;
    private byte[] credentialId;
    private byte[] publicKeyCose;
    private long signCount;
    private @Nullable UUID aaguid;
    private @Nullable String attestationFormat;
    private byte @Nullable [] attestationObject;
    private byte @Nullable [] attestationClientDataJson;
    @Builder.Default
    private Set<AuthenticatorTransportEnum> transports = EnumSet.noneOf(AuthenticatorTransportEnum.class);
    private @Nullable AuthenticatorAttachmentEnum authenticatorAttachment;
    private @Nullable Boolean discoverable;
    private boolean uvInitialized;
    private boolean backupEligible;
    private boolean backupState;
    private @Nullable String label;
    private @Nullable OffsetDateTime lastUsedAt;
    private @Nullable WebauthnRevokedReasonEnum revokedReason;

    public static Result<WebauthnCredentialEntity> register(UUID id,
                                                            UUID userId,
                                                            NewCredential data,
                                                            @Nullable String label,
                                                            OffsetDateTime now) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(now, "now");

        int idLength = data.credentialId().length;
        if (idLength < CREDENTIAL_ID_MIN_BYTES || idLength > CREDENTIAL_ID_MAX_BYTES) {
            throw new IllegalArgumentException("credentialId must have between "
                    + CREDENTIAL_ID_MIN_BYTES + " and " + CREDENTIAL_ID_MAX_BYTES + " bytes");
        }
        if (data.publicKeyCose().length == 0) {
            throw new IllegalArgumentException("publicKeyCose cannot be empty");
        }
        if (data.signCount() < 0) {
            throw new IllegalArgumentException("signCount must be >= 0");
        }
        if (data.backupState() && !data.backupEligible()) {
            throw new IllegalArgumentException("backupState requires backupEligible");
        }
        String format = data.attestationFormat();
        if (format != null && format.length() > ATTESTATION_FORMAT_MAX_LENGTH) {
            throw new IllegalArgumentException("attestationFormat exceeds " + ATTESTATION_FORMAT_MAX_LENGTH + " characters");
        }

        String normalizedLabel = blankToNull(label);
        if (normalizedLabel != null && normalizedLabel.length() > LABEL_MAX_LENGTH) {
            return Result.validation(Map.of("label", List.of("exceeds the allowed size")));
        }

        WebauthnCredentialEntity credential = WebauthnCredentialEntity.builder()
                .id(id)
                .version(0)
                .createdAt(now)
                .updatedAt(now)
                .userId(userId)
                .registeredDeviceId(data.registeredDeviceId())
                .credentialId(data.credentialId().clone())
                .publicKeyCose(data.publicKeyCose().clone())
                .signCount(data.signCount())
                .aaguid(data.aaguid())
                .attestationFormat(format)
                .attestationObject(copy(data.attestationObject()))
                .attestationClientDataJson(copy(data.attestationClientDataJson()))
                .transports(copyTransports(data.transports()))
                .authenticatorAttachment(data.authenticatorAttachment())
                .discoverable(data.discoverable())
                .uvInitialized(data.userVerified())
                .backupEligible(data.backupEligible())
                .backupState(data.backupState())
                .label(normalizedLabel)
                .build();

        return Result.ok(credential);
    }

    public SignCountStatus evaluateSignCount(long receivedSignCount) {
        if (receivedSignCount < 0) {
            throw new IllegalArgumentException("receivedSignCount must be >= 0");
        }
        if (receivedSignCount == 0 && signCount == 0) {
            return SignCountStatus.NOT_SUPPORTED;
        }
        return receivedSignCount > signCount ? SignCountStatus.OK : SignCountStatus.CLONE_SUSPECTED;
    }

    public Result<SignCountStatus> recordAssertion(long receivedSignCount,
                                                   boolean userVerified,
                                                   boolean receivedBackupEligible,
                                                   boolean receivedBackupState,
                                                   OffsetDateTime now) {
        Objects.requireNonNull(now, "now");

        if (!isActive()) {
            return Result.unauthorized("Passkey is not active");
        }
        if (receivedBackupEligible != backupEligible) {
            return Result.unauthorized("Passkey backup eligibility changed");
        }
        if (receivedBackupState && !receivedBackupEligible) {
            return Result.unauthorized("Passkey backup flags are inconsistent");
        }

        SignCountStatus status = evaluateSignCount(receivedSignCount);
        if (status == SignCountStatus.CLONE_SUSPECTED) {
            return Result.unauthorized("Possible cloned authenticator");
        }

        if (status == SignCountStatus.OK) {
            this.signCount = receivedSignCount;
        }
        if (userVerified) {
            this.uvInitialized = true;
        }
        this.backupState = receivedBackupState;
        this.lastUsedAt = now;

        return Result.ok(status);
    }

    public Result<Void> rename(@Nullable String newLabel, OffsetDateTime now) {
        if (!isActive()) {
            return Result.notFound("Passkey not found");
        }

        String normalized = blankToNull(newLabel);
        if (normalized != null && normalized.length() > LABEL_MAX_LENGTH) {
            return Result.validation(Map.of("label", List.of("exceeds the allowed size")));
        }

        if (!Objects.equals(this.label, normalized)) {
            this.label = normalized;
            touch(now);
        }
        return Result.ok();
    }

    public void remove(WebauthnRevokedReasonEnum reason, OffsetDateTime now) {
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(now, "now");
        if (isDeleted()) {
            return;
        }
        this.revokedReason = reason;
        softDelete(now);
    }

    public boolean isActive() {
        return !isDeleted();
    }

    public boolean belongsTo(UUID otherUserId) {
        return userId.equals(otherUserId);
    }

    public boolean wasRegisteredOn(UUID deviceId) {
        return deviceId.equals(registeredDeviceId);
    }

    public boolean isSynced() {
        return backupEligible && backupState;
    }

    public boolean isDiscoverable() {
        return Boolean.TRUE.equals(discoverable);
    }

    public boolean isPlatformAuthenticator() {
        return authenticatorAttachment == AuthenticatorAttachmentEnum.PLATFORM;
    }

    public boolean hasKnownAaguid() {
        return aaguid != null && !ZERO_AAGUID.equals(aaguid);
    }

    public byte[] getCredentialId() {
        return credentialId.clone();
    }

    public byte[] getPublicKeyCose() {
        return publicKeyCose.clone();
    }

    public byte @Nullable [] getAttestationObject() {
        return copy(attestationObject);
    }

    public byte @Nullable [] getAttestationClientDataJson() {
        return copy(attestationClientDataJson);
    }

    public Set<AuthenticatorTransportEnum> getTransports() {
        return copyTransports(transports);
    }

    private static byte @Nullable [] copy(byte @Nullable [] value) {
        return value == null ? null : value.clone();
    }

    private static Set<AuthenticatorTransportEnum> copyTransports(Set<AuthenticatorTransportEnum> value) {
        return value.isEmpty() ? EnumSet.noneOf(AuthenticatorTransportEnum.class) : EnumSet.copyOf(value);
    }

    private static @Nullable String blankToNull(@Nullable String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }

    @Override
    public String toString() {
        return "WebauthnCredentialEntity[id=" + id + ", userId=" + userId + ", label=" + label
                + ", synced=" + isSynced() + ", deleted=" + isDeleted() + "]";
    }
}