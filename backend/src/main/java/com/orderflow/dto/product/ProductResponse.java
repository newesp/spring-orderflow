package com.orderflow.dto.product;

import com.orderflow.domain.entity.Product;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record ProductResponse(
        UUID id,
        String name,
        String slug,
        String description,
        Integer price,
        List<String> imagePaths,
        boolean featured,
        boolean active,
        boolean isDigital,
        String digitalFilePath,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    public static ProductResponse from(Product p) {
        return new ProductResponse(
                p.getId(),
                p.getName(),
                p.getSlug(),
                p.getDescription(),
                p.getPrice(),
                p.getImagePaths(),
                p.isFeatured(),
                p.isActive(),
                p.isDigital(),
                p.getDigitalFilePath(),
                p.getCreatedAt(),
                p.getUpdatedAt()
        );
    }
}
