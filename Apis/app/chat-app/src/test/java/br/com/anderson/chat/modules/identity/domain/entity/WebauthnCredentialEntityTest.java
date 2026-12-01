package br.com.anderson.chat.modules.identity.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.UUID;

import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity.NewCredential;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity.SignCountStatus;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorTransportEnum;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class WebauthnCredentialEntityTest {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-0000000000c1");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime T1 = T0.plusMinutes(5);

    private static byte[] bytes(int size, int value) {
        byte[] array = new byte[size];
        Arrays.fill(array, (byte) value);
        return array;
    }

    private static NewCredential data(long signCount, boolean backupEligible, boolean backupState) {
        return new NewCredential(
                bytes(32, 1),
                bytes(77, 2),
                signCount,
                new UUID(0L, 0L),
                "none",
                null,
                null,
                EnumSet.of(AuthenticatorTransportEnum.HYBRID, AuthenticatorTransportEnum.INTERNAL),
                true,
                backupEligible,
                backupState);
    }

    private static WebauthnCredentialEntity credential(long signCount) {
        return WebauthnCredentialEntity.register(ID, USER_ID, data(signCount, false, false), "YubiKey", T0).requireData();
    }

    private static WebauthnCredentialEntity syncedPasskey() {
        return WebauthnCredentialEntity.register(ID, USER_ID, data(0, true, true), "iPhone", T0).requireData();
    }

    @Nested
    class Cadastro {

        @Test
        void registraComOsDadosVerificados() {
            WebauthnCredentialEntity credential = credential(5);

            assertThat(credential.getUserId()).isEqualTo(USER_ID);
            assertThat(credential.getCredentialId()).isEqualTo(bytes(32, 1));
            assertThat(credential.getSignCount()).isEqualTo(5);
            assertThat(credential.isUvInitialized()).isTrue();
            assertThat(credential.getLabel()).isEqualTo("YubiKey");
            assertThat(credential.getTransports())
                    .containsExactlyInAnyOrder(AuthenticatorTransportEnum.HYBRID, AuthenticatorTransportEnum.INTERNAL);
            assertThat(credential.getVersion()).isZero();
            assertThat(credential.isActive()).isTrue();
            assertThat(credential.belongsTo(USER_ID)).isTrue();
        }

        @Test
        void labelLongoViraErroDeValidacao() {
            Result<WebauthnCredentialEntity> result =
                    WebauthnCredentialEntity.register(ID, USER_ID, data(0, false, false), "x".repeat(65), T0);

            assertThat(result.getValidationErrors()).containsKey("label");
        }

        @Test
        void dadosTecnicosInvalidosLancamExcecao() {
            NewCredential idCurto = new NewCredential(bytes(8, 1), bytes(77, 2), 0, null, null, null, null,
                    EnumSet.noneOf(AuthenticatorTransportEnum.class), false, false, false);
            NewCredential semChave = new NewCredential(bytes(32, 1), new byte[0], 0, null, null, null, null,
                    EnumSet.noneOf(AuthenticatorTransportEnum.class), false, false, false);

            assertThatThrownBy(() -> WebauthnCredentialEntity.register(ID, USER_ID, idCurto, null, T0))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> WebauthnCredentialEntity.register(ID, USER_ID, semChave, null, T0))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void aaguidZeradoEDesconhecido() {
            assertThat(credential(0).hasKnownAaguid()).isFalse();
        }

        @Test
        void arraysETransportsSaoCopiados() {
            WebauthnCredentialEntity credential = credential(0);

            credential.getCredentialId()[0] = 9;
            credential.getPublicKeyCose()[0] = 9;
            credential.getTransports().clear();

            assertThat(credential.getCredentialId()).isEqualTo(bytes(32, 1));
            assertThat(credential.getPublicKeyCose()).isEqualTo(bytes(77, 2));
            assertThat(credential.getTransports()).hasSize(2);
        }
    }

    @Nested
    class SignCount {

        @Test
        void contadorQueAvancaEOk() {
            WebauthnCredentialEntity credential = credential(5);

            Result<SignCountStatus> result = credential.recordAssertion(6, true, false, false, T1);

            assertThat(result.requireData()).isEqualTo(SignCountStatus.OK);
            assertThat(credential.getSignCount()).isEqualTo(6);
            assertThat(credential.getLastUsedAt()).isEqualTo(T1);
        }

        @Test
        void zeroComZeroEAutenticadorSemContador() {
            WebauthnCredentialEntity passkey = syncedPasskey();

            Result<SignCountStatus> result = passkey.recordAssertion(0, true, true, true, T1);

            assertThat(result.requireData()).isEqualTo(SignCountStatus.NOT_SUPPORTED);
            assertThat(passkey.getSignCount()).isZero();
        }

        @Test
        void contadorIgualOuMenorSugereClone() {
            WebauthnCredentialEntity credential = credential(5);

            assertThat(credential.evaluateSignCount(5)).isEqualTo(SignCountStatus.CLONE_SUSPECTED);
            assertThat(credential.evaluateSignCount(3)).isEqualTo(SignCountStatus.CLONE_SUSPECTED);

            Result<SignCountStatus> result = credential.recordAssertion(3, true, false, false, T1);

            assertThat(result.getStatus()).isEqualTo(401);
            assertThat(credential.getSignCount()).isEqualTo(5);
            assertThat(credential.getLastUsedAt()).isNull();
        }

        @Test
        void contadorQueVoltaAZeroDepoisDeUsadoSugereClone() {
            assertThat(credential(5).evaluateSignCount(0)).isEqualTo(SignCountStatus.CLONE_SUSPECTED);
        }
    }

    @Nested
    class FlagsDeBackupEUv {

        @Test
        void backupEligibleNaoPodeMudar() {
            WebauthnCredentialEntity credential = credential(0);

            assertThat(credential.recordAssertion(1, true, true, false, T1).getStatus()).isEqualTo(401);
        }

        @Test
        void backupStatePodeMudar() {
            WebauthnCredentialEntity credential =
                    WebauthnCredentialEntity.register(ID, USER_ID, data(0, true, false), null, T0).requireData();

            credential.recordAssertion(0, true, true, true, T1);

            assertThat(credential.isSynced()).isTrue();
        }

        @Test
        void uvInitializedNuncaVoltaParaFalse() {
            NewCredential semUv = new NewCredential(bytes(32, 1), bytes(77, 2), 0, null, null, null, null,
                    EnumSet.noneOf(AuthenticatorTransportEnum.class), false, false, false);
            WebauthnCredentialEntity credential = WebauthnCredentialEntity.register(ID, USER_ID, semUv, null, T0).requireData();

            assertThat(credential.isUvInitialized()).isFalse();
            credential.recordAssertion(1, true, false, false, T1);
            assertThat(credential.isUvInitialized()).isTrue();
            credential.recordAssertion(2, false, false, false, T1.plusMinutes(1));
            assertThat(credential.isUvInitialized()).isTrue();
        }

        @Test
        void loginNaoAlteraUpdatedAtNemVersao() {
            WebauthnCredentialEntity credential = credential(0);

            credential.recordAssertion(1, true, false, false, T1);

            assertThat(credential.getUpdatedAt()).isEqualTo(T0);
            assertThat(credential.getVersion()).isZero();
        }
    }

    @Nested
    class Gerenciamento {

        @Test
        void renomeiaERemoveLabel() {
            WebauthnCredentialEntity credential = credential(0);

            assertThat(credential.rename(" Notebook ", T1).isSuccess()).isTrue();
            assertThat(credential.getLabel()).isEqualTo("Notebook");
            assertThat(credential.getUpdatedAt()).isEqualTo(T1);

            credential.rename("  ", T1);
            assertThat(credential.getLabel()).isNull();
        }

        @Test
        void removerEIdempotente() {
            WebauthnCredentialEntity credential = credential(0);

            credential.remove(T1);
            credential.remove(T1.plusMinutes(1));

            assertThat(credential.isActive()).isFalse();
            assertThat(credential.getDeletedAt()).isEqualTo(T1);
        }

        @Test
        void passkeyRemovidaNaoLogaNemRenomeia() {
            WebauthnCredentialEntity credential = credential(0);
            credential.remove(T1);

            assertThat(credential.recordAssertion(1, true, false, false, T1).getStatus()).isEqualTo(401);
            assertThat(credential.rename("Outro", T1).getStatus()).isEqualTo(404);
        }
    }

    @Test
    void toStringNaoExpoeChaves() {
        String text = credential(0).toString();

        assertThat(text).doesNotContain("publicKeyCose", "credentialId=");
    }
}