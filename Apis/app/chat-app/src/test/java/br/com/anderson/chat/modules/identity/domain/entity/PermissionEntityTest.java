package br.com.anderson.chat.modules.identity.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity.Details;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class PermissionEntityTest {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-0000000000e1");
    private static final UUID ADMIN_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime T1 = T0.plusMinutes(5);

    private static final Details DETAILS = new Details("Revisar denúncias", "Analisa denúncias abertas", 2, "amber-500");

    private static PermissionEntity newPermission() {
        return PermissionEntity.create(ID, "report:review", DETAILS, ADMIN_ID, T0).requireData();
    }

    private static PermissionEntity systemPermission() {
        return PermissionEntity.builder()
                .id(UUID.randomUUID())
                .version(0)
                .createdAt(T0)
                .updatedAt(T0)
                .code("user:ban")
                .resource("user")
                .action("ban")
                .name("Banir usuário")
                .displayOrder(0)
                .active(true)
                .system(true)
                .build();
    }

    @Nested
    class Criacao {

        @Test
        void derivaResourceEActionDoCodigo() {
            PermissionEntity permission = newPermission();

            assertThat(permission.getCode()).isEqualTo("report:review");
            assertThat(permission.getResource()).isEqualTo("report");
            assertThat(permission.getAction()).isEqualTo("review");
            assertThat(permission.getAuthority()).isEqualTo("report:review");
            assertThat(permission.isActive()).isTrue();
            assertThat(permission.isSystem()).isFalse();
            assertThat(permission.isEffective()).isTrue();
            assertThat(permission.getCreatedBy()).isEqualTo(ADMIN_ID);
            assertThat(permission.getVersion()).isZero();
        }

        @Test
        void codigoComTresSegmentos() {
            PermissionEntity permission =
                    PermissionEntity.create(ID, "conversation:member:remove", DETAILS, ADMIN_ID, T0).requireData();

            assertThat(permission.getResource()).isEqualTo("conversation");
            assertThat(permission.getAction()).isEqualTo("member:remove");
        }

        @Test
        void normalizaCodigoETextos() {
            Details details = new Details("  Revisar  ", " ", 0, " AMBER-500 ");

            PermissionEntity permission = PermissionEntity.create(ID, " Report:Review ", details, ADMIN_ID, T0).requireData();

            assertThat(permission.getCode()).isEqualTo("report:review");
            assertThat(permission.getName()).isEqualTo("Revisar");
            assertThat(permission.getDescription()).isNull();
            assertThat(permission.getColorKey()).isEqualTo("amber-500");
        }

        @Test
        void rejeitaCodigosForaDoFormato() {
            for (String invalid : new String[] {"report", "report:", ":review", "report:review:x:y", "rep0rt:review", "report:re-view"}) {
                assertThat(PermissionEntity.create(ID, invalid, DETAILS, ADMIN_ID, T0).getValidationErrors())
                        .as(invalid)
                        .containsKey("code");
            }
        }

        @Test
        void rejeitaSegmentoMaiorQueAColuna() {
            String longResource = "a".repeat(33) + ":review";
            String longAction = "report:" + "a".repeat(33);

            assertThat(PermissionEntity.create(ID, longResource, DETAILS, ADMIN_ID, T0).getValidationErrors()).containsKey("code");
            assertThat(PermissionEntity.create(ID, longAction, DETAILS, ADMIN_ID, T0).getValidationErrors()).containsKey("code");
        }

        @Test
        void acumulaErrosDeValidacao() {
            Details details = new Details(" ", "d".repeat(257), -1, "#ff0000");

            Result<PermissionEntity> result = PermissionEntity.create(ID, "X", details, ADMIN_ID, T0);

            assertThat(result.getValidationErrors())
                    .containsOnlyKeys("code", "name", "description", "displayOrder", "colorKey");
        }
    }

    @Nested
    class Edicao {

        @Test
        void atualizaDetalhesSemMudarCodigo() {
            PermissionEntity permission = newPermission();

            Result<Void> result = permission.updateDetails(new Details("Revisar denúncias (N1)", null, 5, null), T1);

            assertThat(result.isSuccess()).isTrue();
            assertThat(permission.getName()).isEqualTo("Revisar denúncias (N1)");
            assertThat(permission.getDisplayOrder()).isEqualTo(5);
            assertThat(permission.getColorKey()).isNull();
            assertThat(permission.getUpdatedAt()).isEqualTo(T1);
            assertThat(permission.getCode()).isEqualTo("report:review");
        }

        @Test
        void semMudancaNaoAlteraUpdatedAt() {
            PermissionEntity permission = newPermission();

            permission.updateDetails(DETAILS, T1);

            assertThat(permission.getUpdatedAt()).isEqualTo(T0);
        }

        @Test
        void permissaoDeSistemaPodeSerEditada() {
            PermissionEntity permission = systemPermission();

            assertThat(permission.updateDetails(new Details("Banir conta", null, 0, null), T1).isSuccess()).isTrue();
            assertThat(permission.getName()).isEqualTo("Banir conta");
        }

        @Test
        void permissaoApagadaNaoEEditada() {
            PermissionEntity permission = newPermission();
            permission.delete(T1);

            assertThat(permission.updateDetails(DETAILS, T1).getStatus()).isEqualTo(404);
        }
    }

    @Nested
    class AtivacaoEExclusao {

        @Test
        void desativaEReativa() {
            PermissionEntity permission = newPermission();

            assertThat(permission.deactivate(T1).isSuccess()).isTrue();
            assertThat(permission.isEffective()).isFalse();
            assertThat(permission.activate(T1).isSuccess()).isTrue();
            assertThat(permission.isEffective()).isTrue();
        }

        @Test
        void permissaoDeSistemaNaoPodeSerDesativadaNemApagada() {
            PermissionEntity permission = systemPermission();

            assertThat(permission.deactivate(T1).getStatus()).isEqualTo(409);
            assertThat(permission.delete(T1).getStatus()).isEqualTo(409);
            assertThat(permission.isEffective()).isTrue();
            assertThat(permission.isCreatedBySystem()).isTrue();
        }

        @Test
        void apagarEIdempotenteERestaurarVoltaAoEstadoAnterior() {
            PermissionEntity permission = newPermission();
            permission.deactivate(T0.plusMinutes(1));

            permission.delete(T1);
            permission.delete(T1.plusMinutes(1));

            assertThat(permission.getDeletedAt()).isEqualTo(T1);
            assertThat(permission.isEffective()).isFalse();

            permission.restore(T1.plusMinutes(2));

            assertThat(permission.isDeleted()).isFalse();
            assertThat(permission.isActive()).isFalse();
        }

        @Test
        void permissaoApagadaNaoAtivaNemDesativa() {
            PermissionEntity permission = newPermission();
            permission.delete(T1);

            assertThat(permission.activate(T1).getStatus()).isEqualTo(404);
            assertThat(permission.deactivate(T1).getStatus()).isEqualTo(404);
        }
    }
}