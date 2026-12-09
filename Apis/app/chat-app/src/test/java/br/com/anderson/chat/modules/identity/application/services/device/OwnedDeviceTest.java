package br.com.anderson.chat.modules.identity.application.services.device;

import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.OTHER_USER_ID;
import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class OwnedDeviceTest {

    @Mock
    private DeviceRepository repository;

    @Test
    void returnsTheLockedDeviceWhenItBelongsToTheUserAndIsActive() {
        DeviceEntity device = DeviceTestData.device();
        when(repository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(device));

        assertThat(OwnedDevice.lockActive(repository, USER_ID, DEVICE_ID)).containsSame(device);
        verify(repository, times(1)).findByIdForUpdate(DEVICE_ID);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void isEmptyWhenTheDeviceDoesNotExist() {
        when(repository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.empty());

        assertThat(OwnedDevice.lockActive(repository, USER_ID, DEVICE_ID)).isEmpty();
    }

    @Test
    void isEmptyWhenTheDeviceBelongsToAnotherUser() {
        when(repository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(DeviceTestData.device()));

        assertThat(OwnedDevice.lockActive(repository, OTHER_USER_ID, DEVICE_ID)).isEmpty();
    }

    @Test
    void isEmptyWhenTheDeviceIsRevoked() {
        when(repository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(DeviceTestData.revokedDevice()));

        assertThat(OwnedDevice.lockActive(repository, USER_ID, DEVICE_ID)).isEmpty();
    }
}