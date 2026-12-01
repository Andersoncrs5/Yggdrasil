package br.com.anderson.chat.modules.identity.domain.enums;

import static br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum.ACTIVE;
import static br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum.BANNED;
import static br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum.DELETED;
import static br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum.SUSPENDED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class UserStatusEnumTest {

    @Test
    void transicoesPermitidas() {
        assertThat(ACTIVE.allowedTransitions()).containsExactlyInAnyOrder(SUSPENDED, BANNED, DELETED);
        assertThat(SUSPENDED.allowedTransitions()).containsExactlyInAnyOrder(ACTIVE, BANNED, DELETED);
        assertThat(BANNED.allowedTransitions()).containsExactlyInAnyOrder(ACTIVE, DELETED);
        assertThat(DELETED.allowedTransitions()).isEmpty();
    }

    @Test
    void banidoNaoVoltaParaSuspenso() {
        assertThat(BANNED.canTransitionTo(SUSPENDED)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(UserStatusEnum.class)
    void deletadoETerminal(UserStatusEnum target) {
        assertThat(DELETED.canTransitionTo(target)).isFalse();
        assertThat(DELETED.isTerminal()).isTrue();
    }

    @Test
    void soAtivoPodeLogar() {
        assertThat(ACTIVE.canLogin()).isTrue();
        assertThat(SUSPENDED.canLogin()).isFalse();
        assertThat(BANNED.canLogin()).isFalse();
        assertThat(DELETED.canLogin()).isFalse();
    }

    @Test
    void restritosSaoSuspensoEBanido() {
        assertThat(SUSPENDED.isRestricted()).isTrue();
        assertThat(BANNED.isRestricted()).isTrue();
        assertThat(ACTIVE.isRestricted()).isFalse();
        assertThat(DELETED.isRestricted()).isFalse();
    }

    @ParameterizedTest
    @EnumSource(UserStatusEnum.class)
    void dbValueIdaEVolta(UserStatusEnum status) {
        assertThat(UserStatusEnum.fromDbValue(status.dbValue())).isEqualTo(status);
    }

    @Test
    void valorDesconhecidoDoBancoFalhaComMensagemClara() {
        assertThatThrownBy(() -> UserStatusEnum.fromDbValue("PENDING"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("PENDING");
    }
}