package br.com.anderson.chat.modules.identity.domain.enums;

import static br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorTransportEnum.HYBRID;
import static br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorTransportEnum.INTERNAL;
import static br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorTransportEnum.SMART_CARD;
import static br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorTransportEnum.USB;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class AuthenticatorTransportEnumTest {

    @Test
    void converteValoresDaApiIgnorandoDesconhecidos() {
        Set<AuthenticatorTransportEnum> result =
                AuthenticatorTransportEnum.fromWebValues(List.of("internal", "HYBRID", "smart-card", "teleporte", "internal"));

        assertThat(result).containsExactlyInAnyOrder(INTERNAL, HYBRID, SMART_CARD);
    }

    @Test
    void textoDoBancoTemOrdemFixa() {
        assertThat(AuthenticatorTransportEnum.toDbValue(EnumSet.of(INTERNAL, USB, HYBRID)))
                .isEqualTo("usb,hybrid,internal");
        assertThat(AuthenticatorTransportEnum.toDbValue(EnumSet.of(HYBRID, INTERNAL, USB)))
                .isEqualTo("usb,hybrid,internal");
    }

    @Test
    void todosCabemNaColuna() {
        String all = AuthenticatorTransportEnum.toDbValue(EnumSet.allOf(AuthenticatorTransportEnum.class));

        assertThat(all).hasSizeLessThanOrEqualTo(AuthenticatorTransportEnum.DB_MAX_LENGTH);
    }

    @Test
    void idaEVoltaDoBanco() {
        Set<AuthenticatorTransportEnum> original = EnumSet.of(HYBRID, INTERNAL);

        assertThat(AuthenticatorTransportEnum.fromDbValue(AuthenticatorTransportEnum.toDbValue(original)))
                .isEqualTo(original);
    }

    @Test
    void vazioViraNullENullViraVazio() {
        assertThat(AuthenticatorTransportEnum.toDbValue(Set.of())).isNull();
        assertThat(AuthenticatorTransportEnum.fromDbValue(null)).isEmpty();
        assertThat(AuthenticatorTransportEnum.fromDbValue(" ")).isEmpty();
    }
}