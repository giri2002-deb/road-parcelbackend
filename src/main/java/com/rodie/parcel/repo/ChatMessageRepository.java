package com.rodie.parcel.repo;

import com.rodie.parcel.entity.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findByChatChatIdOrderByCreatedAtAsc(String chatId);
}
