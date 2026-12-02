package br.com.anderson.chat.configs.mapper.support;

import org.springframework.stereotype.Component;

@Component
public class BooleanMapper {
    public boolean map(Byte value) {
        return value != null && value == 1;
    }

    public Byte map(boolean value) {
        return (byte) (value ? 1 : 0);
    }
}
