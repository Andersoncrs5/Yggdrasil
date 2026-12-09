package br.com.anderson.chat.modules.identity.application.services.userrole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.anderson.chat.modules.identity.application.dto.userrole.rules.UserRoleValidationRules;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

class UserRoleCodeTest {

    @Nested
    class Valid {

        @Test
        void keepsAnAlreadyNormalizedCode() {
            Result<String> result = UserRoleCode.parse("MODERATOR");

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData()).isEqualTo("MODERATOR");
        }

        @Test
        void stripsAndUppercases() {
            assertThat(UserRoleCode.parse("  moderator  ").requireData()).isEqualTo("MODERATOR");
        }

        @ParameterizedTest
        @ValueSource(strings = {"AB", "A_", "ROLE_ADMIN", "ABCDEFGHIJKLMNOPQRSTUVWXYZ_ABCDE"})
        void acceptsBoundaryCodes(String code) {
            assertThat(UserRoleCode.parse(code).isSuccess()).isTrue();
        }
    }

    @Nested
    class Invalid {

        @ParameterizedTest
        @EmptySource
        @ValueSource(strings = {" ", "   ", "\t"})
        void missingCodeIsReported(String code) {
            Result<String> result = UserRoleCode.parse(code);

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsEntry("roleCode", List.of("is required"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"A", "1ADMIN", "_ADMIN", "ADMIN ROLE", "ADMIN-ROLE", "ADMIN1", "ROLE_WITH_MORE_THAN_THIRTY_TWO_CH"})
        void invalidFormatIsReported(String code) {
            Result<String> result = UserRoleCode.parse(code);

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors())
                    .containsEntry("roleCode", List.of(UserRoleValidationRules.ROLE_CODE_MESSAGE));
        }

        @Test
        void nullIsRejected() {
            assertThatThrownBy(() -> UserRoleCode.parse(null)).isInstanceOf(NullPointerException.class);
        }
    }
}