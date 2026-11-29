package com.taskflow.collaboration.controller;

import com.taskflow.collaboration.dto.DirectConversationResponse;
import com.taskflow.collaboration.dto.DirectMessageRequest;
import com.taskflow.collaboration.dto.DirectMessageResponse;
import com.taskflow.collaboration.service.DirectConversationService;
import com.taskflow.common.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/conversations")
public class DirectConversationController {

    private final DirectConversationService conversationService;

    public DirectConversationController(DirectConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @PostMapping("/direct/{otherUserId}")
    public DirectConversationResponse getOrCreate(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID otherUserId) {
        return conversationService.getOrCreate(CurrentUser.userId(jwt), otherUserId);
    }

    @GetMapping("/{conversationId}/messages")
    public List<DirectMessageResponse> listMessages(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID conversationId) {
        return conversationService.listMessages(CurrentUser.userId(jwt), conversationId);
    }

    @PostMapping("/{conversationId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public DirectMessageResponse sendMessage(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID conversationId,
            @Valid @RequestBody DirectMessageRequest request) {
        return conversationService.sendMessage(
                CurrentUser.userId(jwt), conversationId, request);
    }
}
