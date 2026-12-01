package br.com.anderson.chat.modules.identity.domain.entity;

import br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum;
import br.com.anderson.chat.shared.bases.entity.BaseEntity;
import br.com.anderson.chat.shared.result.Result;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

@Getter
@SuperBuilder
public class UserEntity extends BaseEntity {

    public static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-z0-9_]{5,32}$");
    public static final Pattern PHONE_PATTERN = Pattern.compile("^\\+[1-9][0-9]{7,14}$");

    public static final int EMAIL_MAX_LENGTH = 254;
    public static final int DISPLAY_NAME_MAX_LENGTH = 64;
    public static final int BIO_MAX_LENGTH = 256;
    public static final int AVATAR_KEY_MAX_LENGTH = 512;
    public static final int WEBAUTHN_USER_HANDLE_MAX_BYTES = 64;

    private @Nullable String username;
    private @Nullable String phone;
    private @Nullable String email;
    private String displayName;
    private @Nullable String avatarKey;
    private @Nullable String bio;
    private UserStatusEnum status;
    private byte @Nullable [] webauthnUserHandle;
    private @Nullable OffsetDateTime lastSeenAt;

    public static Result<UserEntity> register(UUID id,
                                              @Nullable String phone,
                                              @Nullable String email,
                                              String displayName,
                                              OffsetDateTime now) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(now, "now");

        String normalizedPhone = blankToNull(phone);
        String normalizedEmail = normalizeEmail(email);
        String normalizedName = displayName.strip();

        var errors = new LinkedHashMap<String, List<String>>();

        if (normalizedPhone == null && normalizedEmail == null) {
            errors.put("contact", List.of("phone or email is required"));
        }
        if (normalizedPhone != null && !PHONE_PATTERN.matcher(normalizedPhone).matches()) {
            errors.put("phone", List.of("must be in E.164 format, e.g. +5586999999999"));
        }
        if (normalizedEmail != null && normalizedEmail.length() > EMAIL_MAX_LENGTH) {
            errors.put("email", List.of("exceeds the allowed size"));
        }
        validateDisplayName(normalizedName, errors);

        if (!errors.isEmpty()) {
            return Result.validation(errors);
        }

        UserEntity user = UserEntity.builder()
                .id(id)
                .version(0)
                .createdAt(now)
                .updatedAt(now)
                .phone(normalizedPhone)
                .email(normalizedEmail)
                .displayName(normalizedName)
                .status(UserStatusEnum.ACTIVE)
                .build();

        return Result.ok(user);
    }

    public Result<Void> changeDisplayName(String newDisplayName, OffsetDateTime now) {
        Objects.requireNonNull(newDisplayName, "newDisplayName");

        Result<Void> active = requireActive();
        if (active.isFailure()) return active;

        String normalized = newDisplayName.strip();
        var errors = new LinkedHashMap<String, List<String>>();
        validateDisplayName(normalized, errors);
        if (!errors.isEmpty()) return Result.validation(errors);

        this.displayName = normalized;
        touch(now);
        return Result.ok();
    }

    public Result<Void> changeUsername(@Nullable String newUsername, OffsetDateTime now) {
        Result<Void> active = requireActive();
        if (active.isFailure()) {
            return active;
        }

        String normalized = blankToNull(newUsername);
        if (normalized != null) {
            normalized = normalized.toLowerCase(Locale.ROOT);
            if (!USERNAME_PATTERN.matcher(normalized).matches()) {
                return Result.validation(Map.of("username",
                        List.of("must have 5 to 32 characters: lowercase letters, digits or underscore")));
            }
        }

        this.username = normalized;
        touch(now);
        return Result.ok();
    }

    public Result<Void> changeBio(@Nullable String newBio, OffsetDateTime now) {
        Result<Void> active = requireActive();
        if (active.isFailure()) {
            return active;
        }

        String normalized = blankToNull(newBio);
        if (normalized != null && normalized.length() > BIO_MAX_LENGTH) {
            return Result.validation(Map.of("bio", List.of("exceeds the allowed size")));
        }

        this.bio = normalized;
        touch(now);
        return Result.ok();
    }

    public Result<Void> changeAvatar(@Nullable String newAvatarKey, OffsetDateTime now) {
        Result<Void> active = requireActive();
        if (active.isFailure()) {
            return active;
        }

        String normalized = blankToNull(newAvatarKey);
        if (normalized != null && normalized.length() > AVATAR_KEY_MAX_LENGTH) {
            return Result.validation(Map.of("avatarKey", List.of("exceeds the allowed size")));
        }

        this.avatarKey = normalized;
        touch(now);
        return Result.ok();
    }


    public Result<Void> assignWebauthnUserHandle(byte[] handle, OffsetDateTime now) {
        Objects.requireNonNull(handle, "handle");

        if (this.webauthnUserHandle != null) {
            return Result.conflict("WebAuthn user handle is already assigned");
        }
        if (handle.length == 0 || handle.length > WEBAUTHN_USER_HANDLE_MAX_BYTES) {
            return Result.validation(Map.of("webauthnUserHandle",
                    List.of("must have between 1 and " + WEBAUTHN_USER_HANDLE_MAX_BYTES + " bytes")));
        }

        this.webauthnUserHandle = handle.clone();
        touch(now);
        return Result.ok();
    }

    public byte @Nullable [] getWebauthnUserHandle() {
        return webauthnUserHandle == null ? null : webauthnUserHandle.clone();
    }

    public Result<Void> suspend(OffsetDateTime now) {
        return transitionTo(UserStatusEnum.SUSPENDED, now);
    }

    public Result<Void> ban(OffsetDateTime now) {
        return transitionTo(UserStatusEnum.BANNED, now);
    }

    public Result<Void> activate(OffsetDateTime now) {
        return transitionTo(UserStatusEnum.ACTIVE, now);
    }

    public Result<Void> delete(OffsetDateTime now) {
        Result<Void> result = transitionTo(UserStatusEnum.DELETED, now);
        if (result.isSuccess() && !isDeleted()) {
            softDelete(now);
        }
        return result;
    }

    public boolean canLogin() {
        return status.canLogin() && !isDeleted();
    }

    public void recordLastSeen(OffsetDateTime now) {
        this.lastSeenAt = Objects.requireNonNull(now, "now");
    }

    private Result<Void> transitionTo(UserStatusEnum target, OffsetDateTime now) {
        Objects.requireNonNull(now, "now");

        if (status == target) {
            return Result.ok();
        }
        if (!status.canTransitionTo(target)) {
            return Result.conflict("Cannot change user status from " + status + " to " + target);
        }

        this.status = target;
        touch(now);
        return Result.ok();
    }

    private Result<Void> requireActive() {
        return status == UserStatusEnum.ACTIVE
                ? Result.ok()
                : Result.forbidden("User is not active");
    }

    private static void validateDisplayName(String displayName, Map<String, List<String>> errors) {
        if (displayName.isEmpty()) {
            errors.put("displayName", List.of("is required"));
        } else if (displayName.length() > DISPLAY_NAME_MAX_LENGTH) {
            errors.put("displayName", List.of("exceeds the allowed size"));
        }
    }

    private static @Nullable String normalizeEmail(@Nullable String email) {
        String value = blankToNull(email);
        return value == null ? null : value.toLowerCase(Locale.ROOT);
    }

    private static @Nullable String blankToNull(@Nullable String value) {
        if (value == null)
            return null;

        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }

    @Override
    public String toString() {
        return "UserEntity[id=" + id + ", status=" + status + ", version=" + version + "]";
    }
}