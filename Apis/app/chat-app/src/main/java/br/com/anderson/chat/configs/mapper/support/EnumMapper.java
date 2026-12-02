package br.com.anderson.chat.configs.mapper.support;

import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface EnumMapper {

    default String map(Enum<?> value) {
        return value == null ? null : value.name();
    }

}