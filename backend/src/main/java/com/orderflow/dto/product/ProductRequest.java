package com.orderflow.dto.product;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ProductRequest(
        @NotBlank(message = "Product name is required")
        @Size(max = 255)
        String name,

        @Size(max = 255)
        String slug,

        @Size(max = 5000)
        String description,

        @NotNull(message = "Price is required")
        @Min(value = 0, message = "Price must be >= 0")
        Integer price,

        Boolean featured,
        Boolean active,
        Boolean isDigital,

        @Size(max = 500)
        String digitalFilePath,

        @Size(max = 1000)
        String imageUrl,

        List<String> imagePaths
) {
}
