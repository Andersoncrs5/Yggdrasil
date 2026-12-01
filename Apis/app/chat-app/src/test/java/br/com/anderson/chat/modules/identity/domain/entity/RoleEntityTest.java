package br.com.anderson.chat.modules.identity.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity.Details;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class RoleEntityTest {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-0000000000b1");
    private static final UUID ADMIN_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime T1 = T0.plusMinutes(5);

    private static final Details DETAILS = new Details("Suporte", "Atende denúncias", 3, "headset", "blue-500");

    private static RoleEntity newRole() {
        return RoleEntity.create(ID, "support", DETAILS, ADMIN_ID, T0).requireData();
    }

    /** Role de sistema como viria do banco (seed). */
    private static RoleEntity systemRole() {
        return RoleEntity.builder()
                .id(UUID.randomUUID())
                .version(0)
                .createdAt(T0)
                .updatedAt(T0)
                .code("USER")
                .name("Usuário")
                .displayOrder(0)
                .active(true)
                .system(true)
                .build();
    }

    @Nested
    class Criacao {

        @Test
        void criaAtivaNaoDeSistemaComCodigoMaiusculo() {
            RoleEntity role = newRole();

            assertThat(role.getCode()).isEqualTo("SUPPORT");
            assertThat(role.getName()).isEqualTo("Suporte");
            assertThat(role.isActive()).isTrue();
            assertThat(role.isSystem()).isFalse();
            assertThat(role.isEffective()).isTrue();
            assertThat(role.getCreatedBy()).isEqualTo(ADMIN_ID);
            assertThat(role.isCreatedBySystem()).isFalse();
            assertThat(role.getVersion()).isZero();
        }

        @Test
        void normalizaTextos() {
            Details details = new Details("  Suporte  ", "  ", 0, " HEADSET ", "");

            RoleEntity role = RoleEntity.create(ID, " support ", details, ADMIN_ID, T0).requireData();

            assertThat(role.getName()).isEqualTo("Suporte");
            assertThat(role.getDescription()).isNull();
            assertThat(role.getIconKey()).isEqualTo("headset");
            assertThat(role.getColorKey()).isNull();
        }

        @Test
        void acumulaErrosDeValidacao() {
            Details details = new Details(" ", "d".repeat(257), -1, "ícone inválido", "#ff0000");

            Result<RoleEntity> result = RoleEntity.create(ID, "X", details, ADMIN_ID, T0);

            assertThat(result.getValidationErrors())
                    .containsOnlyKeys("code", "name", "description", "displayOrder", "iconKey", "colorKey");
        }

        @Test
        void chaveDeIconeLimitadaA32Caracteres() {
            Details details = new Details("Suporte", null, 0, "a".repeat(33), null);

            assertThat(RoleEntity.create(ID, "SUPPORT", details, ADMIN_ID, T0).getValidationErrors())
                    .containsKey("iconKey");
        }
    }

    @Nested
    class Edicao {

        @Test
        void atualizaDetalhesEUpdatedAt() {
            RoleEntity role = newRole();

            Result<Void> result = role.updateDetails(new Details("Suporte N1", null, 1, "headset", null), T1);

            assertThat(result.isSuccess()).isTrue();
            assertThat(role.getName()).isEqualTo("Suporte N1");
            assertThat(role.getDescription()).isNull();
            assertThat(role.getUpdatedAt()).isEqualTo(T1);
            assertThat(role.getCode()).isEqualTo("SUPPORT");
        }

        @Test
        void semMudancaNaoAlteraUpdatedAt() {
            RoleEntity role = newRole();

            role.updateDetails(DETAILS, T1);

            assertThat(role.getUpdatedAt()).isEqualTo(T0);
        }

        @Test
        void roleDeSistemaPodeSerEditada() {
            RoleEntity role = systemRole();

            assertThat(role.updateDetails(new Details("Membro", null, 0, null, null), T1).isSuccess()).isTrue();
            assertThat(role.getName()).isEqualTo("Membro");
        }

        @Test
        void roleApagadaNaoEEditada() {
            RoleEntity role = newRole();
            role.delete(T1);

            assertThat(role.updateDetails(DETAILS, T1).getStatus()).isEqualTo(404);
        }
    }

    @Nested
    class AtivacaoEExclusao {

        @Test
        void desativaEReativa() {
            RoleEntity role = newRole();

            assertThat(role.deactivate(T1).isSuccess()).isTrue();
            assertThat(role.isEffective()).isFalse();
            assertThat(role.activate(T1).isSuccess()).isTrue();
            assertThat(role.isEffective()).isTrue();
        }

        @Test
        void roleDeSistemaNaoPodeSerDesativadaNemApagada() {
            RoleEntity role = systemRole();

            assertThat(role.deactivate(T1).getStatus()).isEqualTo(409);
            assertThat(role.delete(T1).getStatus()).isEqualTo(409);
            assertThat(role.isEffective()).isTrue();
            assertThat(role.isCreatedBySystem()).isTrue();
        }

        @Test
        void apagarEIdempotenteERestaurarVoltaAoEstadoAnterior() {
            RoleEntity role = newRole();
            role.deactivate(T0.plusMinutes(1));

            role.delete(T1);
            role.delete(T1.plusMinutes(1));

            assertThat(role.getDeletedAt()).isEqualTo(T1);
            assertThat(role.isEffective()).isFalse();

            role.restore(T1.plusMinutes(2));

            assertThat(role.isDeleted()).isFalse();
            assertThat(role.isActive()).isFalse();
        }

        @Test
        void roleApagadaNaoAtivaNemDesativa() {
            RoleEntity role = newRole();
            role.delete(T1);

            assertThat(role.activate(T1).getStatus()).isEqualTo(404);
            assertThat(role.deactivate(T1).getStatus()).isEqualTo(404);
        }
    }
}