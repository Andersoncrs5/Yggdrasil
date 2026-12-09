package br.com.anderson.chat.modules.identity.application.services.device;

import br.com.anderson.chat.modules.identity.application.commands.device.FindMyDevicesCommand;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.device.FindMyDevicesUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FindMyDevicesService implements FindMyDevicesUseCase {

    private final DeviceRepository deviceRepository;

    @Override
    public @NonNull Result<List<DeviceEntity>> execute(FindMyDevicesCommand command) {
        return Result.ok(deviceRepository.findAllActiveByUserId(command.userId()));
    }
}