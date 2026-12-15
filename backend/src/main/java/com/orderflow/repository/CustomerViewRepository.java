package com.orderflow.repository;

import com.orderflow.domain.entity.CustomerView;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface CustomerViewRepository extends JpaRepository<CustomerView, UUID> {

    @Query("""
            SELECT c FROM CustomerView c
            WHERE (:search IS NULL OR :search = ''
                   OR LOWER(COALESCE(c.displayName, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(c.email, '')) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<CustomerView> search(@Param("search") String search, Pageable pageable);

    List<CustomerView> findByIdIn(Collection<UUID> ids);
}
