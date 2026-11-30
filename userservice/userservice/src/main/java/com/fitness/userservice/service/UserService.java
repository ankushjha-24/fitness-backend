package com.fitness.userservice.service;

import com.fitness.userservice.dto.RegisterRequest;
import com.fitness.userservice.dto.UserResponse;
import com.fitness.userservice.model.User;
import com.fitness.userservice.repository.UserRepository;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

@Service
@AllArgsConstructor
@Slf4j
public class UserService {
    private final UserRepository repository;

    @Transactional
    public UserResponse register(RegisterRequest request) {
        User user = repository.findByKeycloakId(request.getKeycloakId())
                .orElseGet(User::new);
        Optional<User> emailOwner = repository.findByEmail(request.getEmail());
        if (emailOwner.isPresent()
                && !emailOwner.get().getKeycloakId().equals(request.getKeycloakId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already linked to another account");
        }

        user.setEmail(request.getEmail());
        user.setFirstName(request.getFirstName());
        user.setKeycloakId(request.getKeycloakId());
        user.setLastName(request.getLastName());
        User savedUser = repository.save(user);
        log.info("Synchronized user profile for Keycloak subject");
        return toResponse(savedUser);
    }

    public UserResponse getUser(String userId) {
        User user = repository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        return toResponse(user);
    }

    public Boolean existByKeycloakId(String userId) {
        return repository.existsByKeycloakId(userId);
    }

    private UserResponse toResponse(User user) {
        UserResponse userResponse = new UserResponse();
        userResponse.setId(user.getId());
        userResponse.setEmail(user.getEmail());
        userResponse.setFirstName(user.getFirstName());
        userResponse.setLastName(user.getLastName());
        userResponse.setKeycloakId(user.getKeycloakId());
        userResponse.setCreatedAt(user.getCreatedAt());
        userResponse.setUpdatedAt(user.getUpdatedAt());
        return userResponse;
    }
}
