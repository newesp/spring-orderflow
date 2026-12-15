package com.orderflow.repository;

import com.orderflow.domain.entity.Profile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ProfileRepository extends JpaRepository<Profile, UUID> {

    long countByRole(String role);

    List<Profile> findByIdIn(Collection<UUID> ids);
}
