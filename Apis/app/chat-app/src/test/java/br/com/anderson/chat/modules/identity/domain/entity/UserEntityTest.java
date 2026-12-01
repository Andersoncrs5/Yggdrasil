package br.com.anderson.chat.modules.identity.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class UserEntityTest {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime T1 = T0.plusMinutes(5);

    private static UserEntity newUser() {
        return UserEntity.register(ID, "+5586999999999", null, "Anderson", T0).requireData();
    }

    @Nested
    class Cadastro {

        @Test
        void cadastraAtivoComVersaoZero() {
            UserEntity user = newUser();

            assertThat(user.getId()).isEqualTo(ID);
            assertThat(user.getStatus()).isEqualTo(UserStatusEnum.ACTIVE);
            assertThat(user.getVersion()).isZero();
            assertThat(user.getCreatedAt()).isEqualTo(T0);
            assertThat(user.getUpdatedAt()).isEqualTo(T0);
            assertThat(user.isDeleted()).isFalse();
            assertThat(user.canLogin()).isTrue();
        }

        @Test
        void normalizaEmailENome() {
            UserEntity user = UserEntity.register(ID, null, "  Anderson@Mail.COM ", "  Anderson  ", T0).requireData();

            assertThat(user.getEmail()).isEqualTo("anderson@mail.com");
            assertThat(user.getDisplayName()).isEqualTo("Anderson");
            assertThat(user.getPhone()).isNull();
        }

        @Test
        void exigeTelefoneOuEmail() {
            Result<UserEntity> result = UserEntity.register(ID, " ", null, "Anderson", T0);

            assertThat(result.getValidationErrors()).containsKey("contact");
        }

        @Test
        void rejeitaTelefoneForaDoE164() {
            Result<UserEntity> result = UserEntity.register(ID, "86999999999", null, "Anderson", T0);

            assertThat(result.getValidationErrors()).containsKey("phone");
        }

        @Test
        void rejeitaNomeVazioOuLongo() {
            assertThat(UserEntity.register(ID, "+5586999999999", null, "   ", T0).getValidationErrors())
                    .containsEntry("displayName", List.of("is required"));
            assertThat(UserEntity.register(ID, "+5586999999999", null, "a".repeat(65), T0).getValidationErrors())
                    .containsEntry("displayName", List.of("exceeds the allowed size"));
        }

        @Test
        void acumulaVariosErros() {
            Result<UserEntity> result = UserEntity.register(ID, "123", null, "", T0);

            assertThat(result.getValidationErrors()).containsOnlyKeys("phone", "displayName");
        }
    }

    @Nested
    class Perfil {

        @Test
        void alteraNomeEAtualizaUpdatedAt() {
            UserEntity user = newUser();

            Result<Void> result = user.changeDisplayName(" Novo Nome ", T1);

            assertThat(result.isSuccess()).isTrue();
            assertThat(user.getDisplayName()).isEqualTo("Novo Nome");
            assertThat(user.getUpdatedAt()).isEqualTo(T1);
        }

        @Test
        void usernameViraMinusculoEValidaFormato() {
            UserEntity user = newUser();

            assertThat(user.changeUsername("Anderson_25", T1).isSuccess()).isTrue();
            assertThat(user.getUsername()).isEqualTo("anderson_25");

            assertThat(user.changeUsername("abc", T1).getValidationErrors()).containsKey("username");
            assertThat(user.changeUsername("com espaço", T1).getValidationErrors()).containsKey("username");
        }

        @Test
        void usernameEmBrancoRemove() {
            UserEntity user = newUser();
            user.changeUsername("anderson", T1);

            user.changeUsername("  ", T1);

            assertThat(user.getUsername()).isNull();
        }

        @Test
        void bioEAvatarRespeitamTamanho() {
            UserEntity user = newUser();

            assertThat(user.changeBio("x".repeat(257), T1).getValidationErrors()).containsKey("bio");
            assertThat(user.changeAvatar("k".repeat(513), T1).getValidationErrors()).containsKey("avatarKey");
            assertThat(user.changeBio("Olá!", T1).isSuccess()).isTrue();
            assertThat(user.getBio()).isEqualTo("Olá!");
        }

        @Test
        void usuarioNaoAtivoNaoEditaPerfil() {
            UserEntity user = newUser();
            user.suspend(T1);

            Result<Void> result = user.changeDisplayName("Outro", T1);

            assertThat(result.getStatus()).isEqualTo(403);
            assertThat(user.getDisplayName()).isEqualTo("Anderson");
        }
    }

    @Nested
    class Status {

        @Test
        void suspendeEReativa() {
            UserEntity user = newUser();

            assertThat(user.suspend(T1).isSuccess()).isTrue();
            assertThat(user.canLogin()).isFalse();
            assertThat(user.activate(T1).isSuccess()).isTrue();
            assertThat(user.canLogin()).isTrue();
        }

        @Test
        void transicaoInvalidaViraConflict() {
            UserEntity user = newUser();
            user.ban(T1);

            Result<Void> result = user.suspend(T1);

            assertThat(result.getStatus()).isEqualTo(409);
            assertThat(user.getStatus()).isEqualTo(UserStatusEnum.BANNED);
        }

        @Test
        void mesmaTransicaoEIdempotente() {
            UserEntity user = newUser();
            user.suspend(T1);

            assertThat(user.suspend(T1).isSuccess()).isTrue();
        }

        @Test
        void deleteMarcaStatusEDeletedAtJuntos() {
            UserEntity user = newUser();

            assertThat(user.delete(T1).isSuccess()).isTrue();
            assertThat(user.getStatus()).isEqualTo(UserStatusEnum.DELETED);
            assertThat(user.getDeletedAt()).isEqualTo(T1);
            assertThat(user.getUpdatedAt()).isEqualTo(T1);
            assertThat(user.canLogin()).isFalse();
        }

        @Test
        void contaExcluidaNaoVoltaAAtivo() {
            UserEntity user = newUser();
            user.delete(T1);

            assertThat(user.activate(T1).getStatus()).isEqualTo(409);
        }
    }

    @Nested
    class WebauthnEPresenca {

        @Test
        void handleEDefinidoUmaVezECopiado() {
            UserEntity user = newUser();
            byte[] handle = new byte[] {1, 2, 3};

            assertThat(user.assignWebauthnUserHandle(handle, T1).isSuccess()).isTrue();

            handle[0] = 9;
            byte[] returned = user.getWebauthnUserHandle();
            returned[1] = 9;

            assertThat(user.getWebauthnUserHandle()).containsExactly(1, 2, 3);
            assertThat(user.assignWebauthnUserHandle(new byte[] {4}, T1).getStatus()).isEqualTo(409);
        }

        @Test
        void handleVazioOuGrandeDemaisEInvalido() {
            UserEntity user = newUser();

            assertThat(user.assignWebauthnUserHandle(new byte[0], T1).hasValidationErrors()).isTrue();
            assertThat(user.assignWebauthnUserHandle(new byte[65], T1).hasValidationErrors()).isTrue();
        }

        @Test
        void lastSeenNaoAlteraUpdatedAt() {
            UserEntity user = newUser();

            user.recordLastSeen(T1);

            assertThat(user.getLastSeenAt()).isEqualTo(T1);
            assertThat(user.getUpdatedAt()).isEqualTo(T0);
        }
    }

    @Test
    void toStringNaoExpoeDadosPessoais() {
        assertThat(newUser().toString()).doesNotContain("+5586999999999", "Anderson");
    }
}