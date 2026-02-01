package com.indoorfarming.dto;

import com.indoorfarming.entity.ProductCategory;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductResponseDto {

    private Long productId;
    private String name;
    private String description;
    private double price;
    private int stockQuantity;
    private String category;
    private String vendorName;
}
