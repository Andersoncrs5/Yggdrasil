package br.com.anderson.chat.configs.mapper;

import br.com.anderson.chat.configs.mapper.support.BooleanMapper;
import br.com.anderson.chat.configs.mapper.support.EnumMapper;
import br.com.anderson.chat.configs.mapper.support.JooqEnumMapper;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.MapperConfig;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@MapperConfig(
        componentModel = MappingConstants.ComponentModel.SPRING,
        injectionStrategy = InjectionStrategy.CONSTRUCTOR,
        unmappedTargetPolicy = ReportingPolicy.IGNORE,
        unmappedSourcePolicy = ReportingPolicy.IGNORE,
        imports = { EnumMapper.class, JooqEnumMapper.class, BooleanMapper.class }
)
public interface CentralMapperConfig {
}