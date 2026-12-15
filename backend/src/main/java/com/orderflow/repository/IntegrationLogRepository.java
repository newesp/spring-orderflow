package com.orderflow.repository;

import com.orderflow.domain.entity.IntegrationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface IntegrationLogRepository
        extends JpaRepository<IntegrationLog, Long>, JpaSpecificationExecutor<IntegrationLog> {
}
