package br.com.anderson.chat.modules.identity.application.services.device;

import br.com.anderson.chat.modules.identity.application.commands.device.FindAllDevicesCommand;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.device.FindAllDevicesUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.shared.page.Page;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FindAllDevicesService implements FindAllDevicesUseCase {

    private final DeviceRepository deviceRepository;

    @Override
    public @NonNull Result<Page<DeviceEntity>> execute(FindAllDevicesCommand command) {
        return deviceRepository.search(command.dto());
    }
}