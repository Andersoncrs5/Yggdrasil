package br.com.anderson.chat.shared.bases.repository.enums;

public enum SoftDeleteOutcomeEnum {

    DELETED,
    NOT_FOUND,
    VERSION_CONFLICT,
    ALREADY_DELETED;

    public boolean isApplied() {
        return this == DELETED;
    }
}