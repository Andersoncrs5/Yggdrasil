package br.com.anderson.chat.modules.identity.domain.enums;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

public enum UserStatusEnum {
    ACTIVE,
    SUSPENDED,
    BANNED,
    DELETED;

    public Set<UserStatusEnum> allowedTransitions() {
        return switch (this) {
            case ACTIVE -> EnumSet.of(SUSPENDED, BANNED, DELETED);
            case SUSPENDED -> EnumSet.of(ACTIVE, BANNED, DELETED);
            case BANNED -> EnumSet.of(ACTIVE, DELETED);
            case DELETED -> EnumSet.noneOf(UserStatusEnum.class);
        };
    }

    public boolean canTransitionTo(UserStatusEnum target) {
        Objects.requireNonNull(target, "target");
        return allowedTransitions().contains(target);
    }

    public boolean canLogin() {
        return this == ACTIVE;
    }

    public boolean isRestricted() {
        return this == SUSPENDED || this == BANNED;
    }

    public boolean isTerminal() {
        return allowedTransitions().isEmpty();
    }

    public String dbValue() {
        return name();
    }

    public static UserStatusEnum fromDbValue(String value) {
        Objects.requireNonNull(value, "value");
        for (UserStatusEnum status : values()) {
            if (status.name().equals(value)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown user status in database: " + value);
    }
}