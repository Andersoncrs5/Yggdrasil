package br.com.anderson.chat.modules.identity.application.services.rolepermission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules;
import br.com.anderson.chat.modules.identity.application.dto.role.rules.RoleValidationRules;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

class RolePermissionCodesTest {

    @Nested
    class Valid {

        @Test
        void keepsAlreadyNormalizedCodes() {
            Result<RolePermissionCodes> result = RolePermissionCodes.parse("MODERATOR", "report:read");

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData().roleCode()).isEqualTo("MODERATOR");
            assertThat(result.requireData().permissionCode()).isEqualTo("report:read");
        }

        @Test
        void uppercasesTheRoleAndLowercasesThePermission() {
            RolePermissionCodes codes = RolePermissionCodes.parse("  moderator  ", "  REPORT:Read  ").requireData();

            assertThat(codes.roleCode()).isEqualTo("MODERATOR");
            assertThat(codes.permissionCode()).isEqualTo("report:read");
        }
    }

    @Nested
    class Invalid {

        @ParameterizedTest
        @EmptySource
        @ValueSource(strings = {" ", "\t"})
        void missingRoleCodeIsReported(String roleCode) {
            Result<RolePermissionCodes> result = RolePermissionCodes.parse(roleCode, "report:read");

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors())
                    .containsEntry("roleCode", List.of("is required"))
                    .doesNotContainKey("permissionCode");
        }

        @ParameterizedTest
        @EmptySource
        @ValueSource(strings = {" ", "\t"})
        void missingPermissionCodeIsReported(String permissionCode) {
            Result<RolePermissionCodes> result = RolePermissionCodes.parse("MODERATOR", permissionCode);

            assertThat(result.getValidationErrors())
                    .containsEntry("permissionCode", List.of("is required"))
                    .doesNotContainKey("roleCode");
        }

        @ParameterizedTest
        @ValueSource(strings = {"A", "1ADMIN", "_ADMIN", "ADMIN ROLE", "ADMIN-ROLE"})
        void invalidRoleCodeIsReported(String roleCode) {
            Result<RolePermissionCodes> result = RolePermissionCodes.parse(roleCode, "report:read");

            assertThat(result.getValidationErrors())
                    .containsEntry("roleCode", List.of(RoleValidationRules.CODE_MESSAGE));
        }

        @ParameterizedTest
        @ValueSource(strings = {"report", "report:", ":read", "report read"})
        void invalidPermissionCodeIsReported(String permissionCode) {
            Result<RolePermissionCodes> result = RolePermissionCodes.parse("MODERATOR", permissionCode);

            assertThat(result.getValidationErrors())
                    .containsEntry("permissionCode", List.of(PermissionValidationRules.CODE_MESSAGE));
        }

        @Test
        void reportsBothErrorsAtOnce() {
            Result<RolePermissionCodes> result = RolePermissionCodes.parse("1ADMIN", "");

            assertThat(result.getValidationErrors()).containsOnlyKeys("roleCode", "permissionCode");
        }

        @Test
        void nullInputIsRejected() {
            assertThatThrownBy(() -> RolePermissionCodes.parse(null, "report:read"))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> RolePermissionCodes.parse("MODERATOR", null))
                    .isInstanceOf(NullPointerException.class);
        }
    }
}