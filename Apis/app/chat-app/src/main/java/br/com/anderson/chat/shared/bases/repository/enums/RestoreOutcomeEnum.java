package br.com.anderson.chat.shared.bases.repository.enums;

public enum RestoreOutcomeEnum {

    RESTORED,
    NOT_FOUND,
    VERSION_CONFLICT,
    NOT_DELETED;

    public boolean isApplied() {
        return this == RESTORED;
    }
}