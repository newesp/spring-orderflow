package com.orderflow.service;

import com.orderflow.domain.entity.Product;
import com.orderflow.dto.common.PageResponse;
import com.orderflow.dto.product.ProductRequest;
import com.orderflow.dto.product.ProductResponse;
import com.orderflow.exception.ApiException;
import com.orderflow.exception.DemoAdminForbiddenException;
import com.orderflow.exception.ResourceNotFoundException;
import com.orderflow.repository.ProductRepository;
import com.orderflow.security.AdminPrincipal;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final IntegrationService integrationService;
    private final DashboardCacheInvalidator dashboardCacheInvalidator;

    public ProductService(
            ProductRepository productRepository,
            IntegrationService integrationService,
            DashboardCacheInvalidator dashboardCacheInvalidator
    ) {
        this.productRepository = productRepository;
        this.integrationService = integrationService;
        this.dashboardCacheInvalidator = dashboardCacheInvalidator;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> listProducts(String search, String status, int page, int perPage) {
        Specification<Product> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("slug")), pattern)
                ));
            }
            if (status != null && !status.isBlank()) {
                switch (status.trim().toLowerCase(Locale.ROOT)) {
                    case "active" -> predicates.add(cb.isTrue(root.get("active")));
                    case "inactive" -> predicates.add(cb.isFalse(root.get("active")));
                    case "featured" -> predicates.add(cb.isTrue(root.get("featured")));
                    default -> { /* ignore unknown filter */ }
                }
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        PageRequest pageable = PageRequest.of(
                Math.max(0, page - 1),
                Math.min(Math.max(perPage, 1), 100),
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        Page<ProductResponse> result = productRepository.findAll(spec, pageable).map(ProductResponse::from);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public ProductResponse getProduct(UUID id) {
        Product product = findOrThrow(id);
        return ProductResponse.from(product);
    }

    @Transactional
    public ProductResponse createProduct(ProductRequest request) {
        String slug = resolveSlug(request.slug(), request.name());
        if (productRepository.existsBySlug(slug)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Slug '" + slug + "' is already taken.");
        }

        Product product = new Product();
        product.setName(request.name().trim());
        product.setSlug(slug);
        product.setDescription(request.description() != null ? request.description() : "");
        product.setPrice(request.price());
        product.setImagePaths(resolveImagePaths(request, List.of()));
        product.setFeatured(Boolean.TRUE.equals(request.featured()));
        product.setActive(request.active() == null || request.active());
        product.setDigital(Boolean.TRUE.equals(request.isDigital()));
        product.setDigitalFilePath(request.digitalFilePath());

        Product saved = productRepository.save(product);
        dashboardCacheInvalidator.evictAfterCommit();
        return ProductResponse.from(saved);
    }

    @Transactional
    public ProductResponse updateProduct(UUID id, ProductRequest request) {
        Product product = findOrThrow(id);

        String slug = resolveSlug(request.slug(), request.name());
        if (productRepository.existsBySlugAndIdNot(slug, id)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Slug '" + slug + "' is already taken.");
        }

        Map<String, Object> changes = new LinkedHashMap<>();
        String newName = request.name().trim();
        String newDescription = request.description() != null ? request.description() : "";
        List<String> newImagePaths = resolveImagePaths(request, product.getImagePaths());
        boolean newFeatured = Boolean.TRUE.equals(request.featured());
        boolean newActive = Boolean.TRUE.equals(request.active());
        boolean newDigital = Boolean.TRUE.equals(request.isDigital());

        recordChange(changes, "name", product.getName(), newName);
        recordChange(changes, "slug", product.getSlug(), slug);
        recordChange(changes, "description", product.getDescription(), newDescription);
        recordChange(changes, "price", product.getPrice(), request.price());
        recordChange(changes, "image_paths", product.getImagePaths(), newImagePaths);
        recordChange(changes, "featured", product.isFeatured(), newFeatured);
        recordChange(changes, "active", product.isActive(), newActive);
        recordChange(changes, "is_digital", product.isDigital(), newDigital);
        recordChange(changes, "digital_file_path", product.getDigitalFilePath(), request.digitalFilePath());

        product.setName(newName);
        product.setSlug(slug);
        product.setDescription(newDescription);
        product.setPrice(request.price());
        product.setImagePaths(newImagePaths);
        product.setFeatured(newFeatured);
        product.setActive(newActive);
        product.setDigital(newDigital);
        product.setDigitalFilePath(request.digitalFilePath());

        Product saved = productRepository.save(product);
        integrationService.handleProductUpdated(saved.getId().toString(), changes);
        dashboardCacheInvalidator.evictAfterCommit();
        return ProductResponse.from(saved);
    }

    @Transactional
    public Map<String, Object> toggleStatus(UUID id) {
        Product product = findOrThrow(id);
        boolean newActive = !product.isActive();
        product.setActive(newActive);
        productRepository.save(product);

        integrationService.handleProductUpdated(product.getId().toString(), Map.of("active", newActive));
        dashboardCacheInvalidator.evictAfterCommit();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", product.getId());
        data.put("active", product.isActive());
        return data;
    }

    @Transactional
    public void deleteProduct(UUID id, AdminPrincipal principal) {
        if (principal != null && principal.demo()) {
            throw new DemoAdminForbiddenException();
        }
        Product product = findOrThrow(id);
        productRepository.delete(product);
        dashboardCacheInvalidator.evictAfterCommit();
    }

    private Product findOrThrow(UUID id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
    }

    private List<String> resolveImagePaths(ProductRequest request, List<String> fallback) {
        if (request.imageUrl() != null) {
            String trimmed = request.imageUrl().trim();
            return trimmed.isEmpty() ? List.of() : List.of(trimmed);
        }
        if (request.imagePaths() != null) {
            return request.imagePaths();
        }
        return fallback != null ? fallback : List.of();
    }

    private String resolveSlug(String slug, String name) {
        if (slug != null && !slug.isBlank()) {
            return slug.trim().toLowerCase(Locale.ROOT);
        }
        String normalized = Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("[^\\p{ASCII}]", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
        return normalized.isBlank() ? "product-" + UUID.randomUUID().toString().substring(0, 8) : normalized;
    }

    private void recordChange(Map<String, Object> changes, String field, Object oldVal, Object newVal) {
        if (!Objects.equals(oldVal, newVal)) {
            changes.put(field, newVal);
        }
    }
}
