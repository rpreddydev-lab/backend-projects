package com.restbestpractices.mapper;

import com.restbestpractices.dto.ProductDto;
import com.restbestpractices.entity.Product;
import org.mapstruct.*;

/**
 * MapStruct mapper — zero-boilerplate DTO↔Entity conversion.
 */
@Mapper(componentModel = "spring", nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface ProductMapper {

    ProductDto toDto(Product product);

    @Mapping(target = "id",        ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version",   ignore = true)
    Product toEntity(ProductDto dto);

    /** Partial update — merge dto fields into existing entity */
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id",        ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version",   ignore = true)
    void updateEntityFromDto(ProductDto dto, @MappingTarget Product product);
}
