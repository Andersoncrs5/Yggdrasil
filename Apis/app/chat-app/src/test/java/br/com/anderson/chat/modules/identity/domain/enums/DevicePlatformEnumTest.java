package br.com.anderson.chat.modules.identity.domain.enums;

import static br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum.ANDROID;
import static br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum.DESKTOP;
import static br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum.IOS;
import static br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum.WEB;
import static br.com.anderson.chat.modules.identity.domain.enums.device.PushProviderEnum.APNS;
import static br.com.anderson.chat.modules.identity.domain.enums.device.PushProviderEnum.FCM;
import static br.com.anderson.chat.modules.identity.domain.enums.device.PushProviderEnum.WEB_PUSH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum;
import br.com.anderson.chat.modules.identity.domain.enums.device.PushProviderEnum;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class DevicePlatformEnumTest {

    @Test
    void provedoresPorPlataforma() {
        assertThat(WEB.supportedPushProviders()).containsExactly(WEB_PUSH);
        assertThat(ANDROID.supportedPushProviders()).containsExactly(FCM);
        assertThat(IOS.supportedPushProviders()).containsExactlyInAnyOrder(APNS, FCM);
        assertThat(DESKTOP.supportedPushProviders()).containsExactly(WEB_PUSH);
    }

    @Test
    void androidNaoAceitaApns() {
        assertThat(ANDROID.supports(APNS)).isFalse();
    }

    @Test
    void mobileEAndroidEIos() {
        assertThat(ANDROID.isMobile()).isTrue();
        assertThat(IOS.isMobile()).isTrue();
        assertThat(WEB.isMobile()).isFalse();
        assertThat(DESKTOP.isMobile()).isFalse();
    }

    @ParameterizedTest
    @EnumSource(DevicePlatformEnum.class)
    void dbValueIdaEVolta(DevicePlatformEnum platform) {
        assertThat(DevicePlatformEnum.fromDbValue(platform.dbValue())).isEqualTo(platform);
    }

    @ParameterizedTest
    @EnumSource(PushProviderEnum.class)
    void pushProviderDbValueIdaEVolta(PushProviderEnum provider) {
        assertThat(PushProviderEnum.fromDbValue(provider.dbValue())).isEqualTo(provider);
    }

    @Test
    void valoresDesconhecidosFalhamComMensagemClara() {
        assertThatThrownBy(() -> DevicePlatformEnum.fromDbValue("TV"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("TV");
        assertThatThrownBy(() -> PushProviderEnum.fromDbValue("HMS"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("HMS");
    }
}