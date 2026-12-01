package br.com.anderson.chat.modules.identity.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum;
import br.com.anderson.chat.modules.identity.domain.enums.device.PushProviderEnum;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class DeviceEntityTest {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-0000000000d1");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime T1 = T0.plusMinutes(5);
    private static final OffsetDateTime T2 = T0.plusMinutes(10);

    private static DeviceEntity newDevice(DevicePlatformEnum platform) {
        return DeviceEntity.register(ID, USER_ID, platform, "Galaxy S24", "1.0.0", T0).requireData();
    }

    @Nested
    class Cadastro {

        @Test
        void cadastraAtivoSemPush() {
            DeviceEntity device = newDevice(DevicePlatformEnum.ANDROID);

            assertThat(device.getUserId()).isEqualTo(USER_ID);
            assertThat(device.getVersion()).isZero();
            assertThat(device.getLastSeenAt()).isEqualTo(T0);
            assertThat(device.isActive()).isTrue();
            assertThat(device.canReceivePush()).isFalse();
            assertThat(device.belongsTo(USER_ID)).isTrue();
            assertThat(device.belongsTo(UUID.randomUUID())).isFalse();
        }

        @Test
        void nomeEVersaoEmBrancoViramNull() {
            DeviceEntity device = DeviceEntity.register(ID, USER_ID, DevicePlatformEnum.WEB, "  ", " ", T0).requireData();

            assertThat(device.getName()).isNull();
            assertThat(device.getAppVersion()).isNull();
        }

        @Test
        void rejeitaNomeEVersaoLongos() {
            Result<DeviceEntity> result = DeviceEntity.register(
                    ID, USER_ID, DevicePlatformEnum.WEB, "n".repeat(65), "v".repeat(33), T0);

            assertThat(result.getValidationErrors()).containsOnlyKeys("name", "appVersion");
        }
    }

    @Nested
    class Push {

        @Test
        void registraTokenCompativelComAPlataforma() {
            DeviceEntity device = newDevice(DevicePlatformEnum.ANDROID);

            Result<Void> result = device.registerPushToken(PushProviderEnum.FCM, " token-123 ", T1);

            assertThat(result.isSuccess()).isTrue();
            assertThat(device.getPushProvider()).isEqualTo(PushProviderEnum.FCM);
            assertThat(device.getPushToken()).isEqualTo("token-123");
            assertThat(device.canReceivePush()).isTrue();
            assertThat(device.getUpdatedAt()).isEqualTo(T1);
        }

        @Test
        void iosAceitaApnsEFcm() {
            assertThat(newDevice(DevicePlatformEnum.IOS).registerPushToken(PushProviderEnum.APNS, "a", T1).isSuccess()).isTrue();
            assertThat(newDevice(DevicePlatformEnum.IOS).registerPushToken(PushProviderEnum.FCM, "f", T1).isSuccess()).isTrue();
        }

        @Test
        void rejeitaProvedorIncompativel() {
            DeviceEntity device = newDevice(DevicePlatformEnum.WEB);

            Result<Void> result = device.registerPushToken(PushProviderEnum.APNS, "token", T1);

            assertThat(result.getValidationErrors()).containsKey("pushProvider");
            assertThat(device.getPushProvider()).isNull();
            assertThat(device.getPushToken()).isNull();
        }

        @Test
        void rejeitaTokenVazioOuLongo() {
            DeviceEntity device = newDevice(DevicePlatformEnum.ANDROID);

            assertThat(device.registerPushToken(PushProviderEnum.FCM, "  ", T1).getValidationErrors()).containsKey("pushToken");
            assertThat(device.registerPushToken(PushProviderEnum.FCM, "t".repeat(513), T1).getValidationErrors()).containsKey("pushToken");
        }

        @Test
        void mesmoTokenNaoAlteraUpdatedAt() {
            DeviceEntity device = newDevice(DevicePlatformEnum.ANDROID);
            device.registerPushToken(PushProviderEnum.FCM, "token", T1);

            device.registerPushToken(PushProviderEnum.FCM, "token", T2);

            assertThat(device.getUpdatedAt()).isEqualTo(T1);
        }

        @Test
        void clearRemoveProviderETokenJuntos() {
            DeviceEntity device = newDevice(DevicePlatformEnum.ANDROID);
            device.registerPushToken(PushProviderEnum.FCM, "token", T1);

            device.clearPushToken(T2);

            assertThat(device.getPushProvider()).isNull();
            assertThat(device.getPushToken()).isNull();
            assertThat(device.canReceivePush()).isFalse();
        }
    }

    @Nested
    class Revogacao {

        @Test
        void revogaELimpaPush() {
            DeviceEntity device = newDevice(DevicePlatformEnum.ANDROID);
            device.registerPushToken(PushProviderEnum.FCM, "token", T1);

            device.revoke(T2);

            assertThat(device.isRevoked()).isTrue();
            assertThat(device.isActive()).isFalse();
            assertThat(device.getRevokedAt()).isEqualTo(T2);
            assertThat(device.getPushToken()).isNull();
            assertThat(device.canReceivePush()).isFalse();
        }

        @Test
        void revogarDuasVezesMantemAPrimeiraData() {
            DeviceEntity device = newDevice(DevicePlatformEnum.WEB);
            device.revoke(T1);

            device.revoke(T2);

            assertThat(device.getRevokedAt()).isEqualTo(T1);
        }

        @Test
        void deviceRevogadoNaoAlteraNada() {
            DeviceEntity device = newDevice(DevicePlatformEnum.ANDROID);
            device.revoke(T1);

            assertThat(device.registerPushToken(PushProviderEnum.FCM, "token", T2).getStatus()).isEqualTo(403);
            assertThat(device.rename("Outro", T2).getStatus()).isEqualTo(403);
            assertThat(device.updateAppVersion("2.0.0", T2).getStatus()).isEqualTo(403);
        }
    }

    @Nested
    class DadosEPresenca {

        @Test
        void renomeiaEAtualizaVersaoSoQuandoMuda() {
            DeviceEntity device = newDevice(DevicePlatformEnum.ANDROID);

            device.rename("Galaxy S24", T1);
            assertThat(device.getUpdatedAt()).isEqualTo(T0);

            device.updateAppVersion("1.1.0", T2);
            assertThat(device.getAppVersion()).isEqualTo("1.1.0");
            assertThat(device.getUpdatedAt()).isEqualTo(T2);
        }

        @Test
        void recordSeenNaoAlteraUpdatedAt() {
            DeviceEntity device = newDevice(DevicePlatformEnum.WEB);

            device.recordSeen(T1);

            assertThat(device.getLastSeenAt()).isEqualTo(T1);
            assertThat(device.getUpdatedAt()).isEqualTo(T0);
        }
    }

    @Test
    void toStringNaoExpoeOPushToken() {
        DeviceEntity device = newDevice(DevicePlatformEnum.ANDROID);
        device.registerPushToken(PushProviderEnum.FCM, "segredo-do-token", T1);

        assertThat(device.toString()).doesNotContain("segredo-do-token");
    }
}