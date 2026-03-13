package com.restbestpractices.mapper;

import com.restbestpractices.dto.ProductDto;
import com.restbestpractices.entity.Product;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-03-13T19:13:48+0530",
    comments = "version: 1.5.5.Final, compiler: Eclipse JDT (IDE) 3.45.0.v20260224-0835, environment: Java 25.0.1 (Oracle Corporation)"
)
@Component
public class ProductMapperImpl implements ProductMapper {

    @Override
    public ProductDto toDto(Product product) {
        if ( product == null ) {
            return null;
        }

        ProductDto.ProductDtoBuilder productDto = ProductDto.builder();

        productDto.category( product.getCategory() );
        productDto.createdAt( product.getCreatedAt() );
        productDto.id( product.getId() );
        productDto.name( product.getName() );
        productDto.price( product.getPrice() );
        productDto.stock( product.getStock() );
        productDto.updatedAt( product.getUpdatedAt() );

        return productDto.build();
    }

    @Override
    public Product toEntity(ProductDto dto) {
        if ( dto == null ) {
            return null;
        }

        Product.ProductBuilder product = Product.builder();

        product.category( dto.getCategory() );
        product.name( dto.getName() );
        product.price( dto.getPrice() );
        product.stock( dto.getStock() );

        return product.build();
    }

    @Override
    public void updateEntityFromDto(ProductDto dto, Product product) {
        if ( dto == null ) {
            return;
        }

        if ( dto.getCategory() != null ) {
            product.setCategory( dto.getCategory() );
        }
        if ( dto.getName() != null ) {
            product.setName( dto.getName() );
        }
        if ( dto.getPrice() != null ) {
            product.setPrice( dto.getPrice() );
        }
        if ( dto.getStock() != null ) {
            product.setStock( dto.getStock() );
        }
    }
}
