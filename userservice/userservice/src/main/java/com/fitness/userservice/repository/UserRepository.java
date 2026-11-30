package com.fitness.userservice.repository;

import com.fitness.userservice.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User,String> {
    boolean existsByKeycloakId(String keycloakId);
    java.util.Optional<User> findByKeycloakId(String keycloakId);
    java.util.Optional<User> findByEmail(String email);
}
