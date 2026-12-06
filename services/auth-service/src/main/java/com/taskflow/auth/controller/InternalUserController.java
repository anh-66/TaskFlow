package com.taskflow.auth.controller;

import com.taskflow.auth.dto.PlatformRoleResponse;
import com.taskflow.auth.exception.ResourceNotFoundException;
import com.taskflow.auth.repository.UserRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/internal/users")
public class InternalUserController {
    private final UserRepository userRepository;

    public InternalUserController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/{id}/platform-role")
    public PlatformRoleResponse platformRole(@PathVariable UUID id) {
        return userRepository.findById(id)
                .map(PlatformRoleResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("User account was not found"));
    }
}
