package br.com.anderson.chat.modules.identity.application.services.device;

import br.com.anderson.chat.modules.identity.application.commands.device.FindMyDeviceByIdCommand;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.device.FindMyDeviceByIdUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FindMyDeviceByIdService implements FindMyDeviceByIdUseCase {

    private final DeviceRepository deviceRepository;

    @Override
    public @NonNull Result<DeviceEntity> execute(FindMyDeviceByIdCommand command) {
        return deviceRepository.findActiveByIdAndUserId(command.deviceId(), command.userId())
                .map(Result::ok)
                .orElseGet(() -> Result.notFound("Device not found"));
    }
}