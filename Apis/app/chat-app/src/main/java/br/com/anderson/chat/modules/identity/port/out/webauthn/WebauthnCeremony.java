package br.com.anderson.chat.modules.identity.port.out.webauthn;

import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

public record WebauthnCeremony(
        UUID id,
        WebauthnCeremonyTypeEnum type,
        byte[] challenge,
        @Nullable UUID userId,
        @Nullable UUID deviceId,
        @Nullable SignUpProfile signUp
) {

    public static final int CHALLENGE_BYTES = 32;

    public record SignUpProfile(@Nullable String phone, @Nullable String email, String displayName, byte[] userHandle) {

        public SignUpProfile {
            Objects.requireNonNull(displayName, "displayName");
            Objects.requireNonNull(userHandle, "userHandle");
            if (phone == null && email == null) {
                throw new IllegalArgumentException("phone or email is required");
            }
            userHandle = userHandle.clone();
        }

        @Override
        public byte[] userHandle() {
            return userHandle.clone();
        }

        @Override
        public String toString() {
            return "SignUpProfile[hasPhone=" + (phone != null) + ", hasEmail=" + (email != null) + "]";
        }
    }

    public WebauthnCeremony {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(challenge, "challenge");
        if (challenge.length != CHALLENGE_BYTES) {
            throw new IllegalArgumentException("challenge must have " + CHALLENGE_BYTES + " bytes");
        }
        switch (type) {
            case SIGN_UP -> {
                if (userId == null || signUp == null || deviceId != null) {
                    throw new IllegalArgumentException("sign up ceremony requires userId and profile only");
                }
            }
            case ENROLLMENT -> {
                if (userId == null || deviceId != null || signUp != null) {
                    throw new IllegalArgumentException("enrollment ceremony requires userId only");
                }
            }
            case REGISTRATION -> {
                if (userId == null || deviceId == null || signUp != null) {
                    throw new IllegalArgumentException("registration ceremony requires userId and deviceId only");
                }
            }
            case AUTHENTICATION -> {
                if (userId != null || deviceId != null || signUp != null) {
                    throw new IllegalArgumentException("authentication ceremony carries no user data");
                }
            }
        }
        challenge = challenge.clone();
    }

    public static WebauthnCeremony signUp(UUID id, byte[] challenge, UUID userId, SignUpProfile profile) {
        return new WebauthnCeremony(id, WebauthnCeremonyTypeEnum.SIGN_UP, challenge, userId, null, profile);
    }

    public static WebauthnCeremony enrollment(UUID id, byte[] challenge, UUID userId) {
        return new WebauthnCeremony(id, WebauthnCeremonyTypeEnum.ENROLLMENT, challenge, userId, null, null);
    }

    public static WebauthnCeremony registration(UUID id, byte[] challenge, UUID userId, UUID deviceId) {
        return new WebauthnCeremony(id, WebauthnCeremonyTypeEnum.REGISTRATION, challenge, userId, deviceId, null);
    }

    public static WebauthnCeremony authentication(UUID id, byte[] challenge) {
        return new WebauthnCeremony(id, WebauthnCeremonyTypeEnum.AUTHENTICATION, challenge, null, null, null);
    }

    @Override
    public byte[] challenge() {
        return challenge.clone();
    }

    public boolean is(WebauthnCeremonyTypeEnum expected) {
        return type == expected;
    }

    @Override
    public String toString() {
        return "WebauthnCeremony[id=" + id + ", type=" + type + ", userId=" + userId + "]";
    }
}