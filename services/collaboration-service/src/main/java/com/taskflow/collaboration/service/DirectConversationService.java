package com.taskflow.collaboration.service;

import com.taskflow.collaboration.client.OrganizationClient;
import com.taskflow.collaboration.client.NotificationClient;
import com.taskflow.collaboration.dto.DirectMessageNotificationRequest;
import com.taskflow.collaboration.dto.DirectConversationResponse;
import com.taskflow.collaboration.dto.DirectMessageRequest;
import com.taskflow.collaboration.dto.DirectMessageResponse;
import com.taskflow.collaboration.exception.ChatAccessException;
import com.taskflow.collaboration.exception.ConversationNotFoundException;
import com.taskflow.collaboration.exception.InvalidConversationException;
import com.taskflow.common.exception.ServiceUnavailableException;
import feign.FeignException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
public class DirectConversationService {

    private final JdbcTemplate jdbcTemplate;
    private final OrganizationClient organizationClient;
    private final NotificationClient notificationClient;

    public DirectConversationService(
            JdbcTemplate jdbcTemplate,
            OrganizationClient organizationClient,
            NotificationClient notificationClient) {
        this.jdbcTemplate = jdbcTemplate;
        this.organizationClient = organizationClient;
        this.notificationClient = notificationClient;
    }

    @Transactional
    public DirectConversationResponse getOrCreate(UUID currentUserId, UUID otherUserId) {
        requireDistinctUsers(currentUserId, otherUserId);
        requireSharedOrganization(currentUserId, otherUserId);

        String lowUserId = lowerUserId(currentUserId, otherUserId);
        String highUserId = higherUserId(currentUserId, otherUserId);
        DirectConversationResponse existing = findConversation(lowUserId, highUserId, otherUserId);
        if (existing != null) {
            return existing;
        }

        LocalDateTime now = nowUtc();
        String id = UUID.randomUUID().toString();
        try {
            jdbcTemplate.update("""
                    INSERT INTO direct_conversations (
                        id, participant_low_id, participant_high_id, created_at
                    ) VALUES (?, ?, ?, ?)
                    """,
                    id,
                    lowUserId,
                    highUserId,
                    Timestamp.valueOf(now));
        } catch (DuplicateKeyException ignored) {
            // Another request created the same direct conversation concurrently.
        }

        DirectConversationResponse conversation = findConversation(lowUserId, highUserId, otherUserId);
        if (conversation == null) {
            throw new IllegalStateException("Direct conversation was not created");
        }
        return conversation;
    }

    @Transactional(readOnly = true)
    public List<DirectMessageResponse> listMessages(UUID currentUserId, UUID conversationId) {
        ConversationParticipants participants = requireConversation(currentUserId, conversationId);
        requireSharedOrganization(currentUserId, participants.otherUserId(currentUserId));

        List<DirectMessageResponse> messages = jdbcTemplate.query("""
                SELECT id, conversation_id, sender_user_id, content, created_at
                FROM direct_messages
                WHERE conversation_id = ?
                ORDER BY created_at DESC, id DESC
                LIMIT 100
                """,
                (resultSet, rowNum) -> new DirectMessageResponse(
                        UUID.fromString(resultSet.getString("id")),
                        UUID.fromString(resultSet.getString("conversation_id")),
                        UUID.fromString(resultSet.getString("sender_user_id")),
                        resultSet.getString("content"),
                        resultSet.getTimestamp("created_at").toLocalDateTime()),
                conversationId.toString());
        Collections.reverse(messages);
        return messages;
    }

    @Transactional
    public DirectMessageResponse sendMessage(
            UUID currentUserId,
            UUID conversationId,
            DirectMessageRequest request) {
        ConversationParticipants participants = requireConversation(currentUserId, conversationId);
        requireSharedOrganization(currentUserId, participants.otherUserId(currentUserId));

        String messageId = UUID.randomUUID().toString();
        LocalDateTime now = nowUtc();
        String content = request.content().trim();
        jdbcTemplate.update("""
                INSERT INTO direct_messages (
                    id, conversation_id, sender_user_id, content, created_at
                ) VALUES (?, ?, ?, ?, ?)
                """,
                messageId,
                conversationId.toString(),
                currentUserId.toString(),
                content,
                Timestamp.valueOf(now));

        try {
            notificationClient.createDirectMessage(new DirectMessageNotificationRequest(
                    participants.otherUserId(currentUserId),
                    currentUserId,
                    conversationId));
        } catch (FeignException exception) {
            throw new ServiceUnavailableException("Notification service is unavailable", exception);
        }

        return new DirectMessageResponse(
                UUID.fromString(messageId),
                conversationId,
                currentUserId,
                content,
                now);
    }

    private DirectConversationResponse findConversation(
            String lowUserId,
            String highUserId,
            UUID otherUserId) {
        return jdbcTemplate.query("""
                        SELECT id, created_at
                        FROM direct_conversations
                        WHERE participant_low_id = ? AND participant_high_id = ?
                        """,
                (resultSet, rowNum) -> new DirectConversationResponse(
                        UUID.fromString(resultSet.getString("id")),
                        otherUserId,
                        resultSet.getTimestamp("created_at").toLocalDateTime()),
                lowUserId,
                highUserId)
                .stream()
                .findFirst()
                .orElse(null);
    }

    private ConversationParticipants requireConversation(UUID currentUserId, UUID conversationId) {
        return jdbcTemplate.query("""
                        SELECT participant_low_id, participant_high_id
                        FROM direct_conversations
                        WHERE id = ?
                        """,
                (resultSet, rowNum) -> new ConversationParticipants(
                        UUID.fromString(resultSet.getString("participant_low_id")),
                        UUID.fromString(resultSet.getString("participant_high_id"))),
                conversationId.toString())
                .stream()
                .findFirst()
                .map(participants -> {
                    if (!participants.contains(currentUserId)) {
                        throw new ChatAccessException("You are not a participant in this conversation");
                    }
                    return participants;
                })
                .orElseThrow(ConversationNotFoundException::new);
    }

    private void requireSharedOrganization(UUID firstUserId, UUID secondUserId) {
        try {
            if (!organizationClient.shareActiveOrganization(firstUserId, secondUserId)) {
                throw new ChatAccessException("Chat is only available between active members of the same organization");
            }
        } catch (FeignException exception) {
            throw new ServiceUnavailableException("Organization service is unavailable", exception);
        }
    }

    private static void requireDistinctUsers(UUID currentUserId, UUID otherUserId) {
        if (currentUserId.equals(otherUserId)) {
            throw new InvalidConversationException("You cannot start a conversation with yourself");
        }
    }

    private static String lowerUserId(UUID firstUserId, UUID secondUserId) {
        return firstUserId.toString().compareTo(secondUserId.toString()) < 0
                ? firstUserId.toString()
                : secondUserId.toString();
    }

    private static String higherUserId(UUID firstUserId, UUID secondUserId) {
        return firstUserId.toString().compareTo(secondUserId.toString()) < 0
                ? secondUserId.toString()
                : firstUserId.toString();
    }

    private static LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    private record ConversationParticipants(UUID lowUserId, UUID highUserId) {
        boolean contains(UUID userId) {
            return lowUserId.equals(userId) || highUserId.equals(userId);
        }

        UUID otherUserId(UUID userId) {
            if (lowUserId.equals(userId)) {
                return highUserId;
            }
            if (highUserId.equals(userId)) {
                return lowUserId;
            }
            throw new ChatAccessException("You are not a participant in this conversation");
        }
    }
}
