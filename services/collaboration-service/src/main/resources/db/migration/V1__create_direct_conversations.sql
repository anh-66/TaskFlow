CREATE TABLE direct_conversations (
    id CHAR(36) NOT NULL PRIMARY KEY,
    participant_low_id CHAR(36) NOT NULL,
    participant_high_id CHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT uq_direct_conversation_participants
        UNIQUE (participant_low_id, participant_high_id)
);

CREATE TABLE direct_messages (
    id CHAR(36) NOT NULL PRIMARY KEY,
    conversation_id CHAR(36) NOT NULL,
    sender_user_id CHAR(36) NOT NULL,
    content VARCHAR(4000) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_direct_messages_conversation
        FOREIGN KEY (conversation_id) REFERENCES direct_conversations (id)
        ON DELETE CASCADE,
    INDEX idx_direct_messages_conversation_created (conversation_id, created_at)
);
