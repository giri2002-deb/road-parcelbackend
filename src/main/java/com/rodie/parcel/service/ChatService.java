package com.rodie.parcel.service;

import com.rodie.parcel.dto.ChatMessageResponse;
import com.rodie.parcel.dto.ChatResponse;
import com.rodie.parcel.dto.SendMessageRequest;
import com.rodie.parcel.entity.Chat;
import com.rodie.parcel.entity.ChatMessage;
import com.rodie.parcel.entity.Delivery;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.ChatMessageRepository;
import com.rodie.parcel.repo.ChatRepository;
import com.rodie.parcel.repo.DeliveryRepository;
import com.rodie.parcel.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatRepository chatRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final DeliveryRepository deliveryRepository;
    private final UserRepository userRepository;
    private final Random random = new Random();

    @Transactional
    public ChatResponse createChat(String parcelId, String username) {
        User requester = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found")));

        // Check if chat already exists for this parcel
        if (chatRepository.findByParcelParcelId(parcelId).isPresent()) {
            return mapToResponse(chatRepository.findByParcelParcelId(parcelId).get());
        }

        // Get delivery to find assignee traveler
        Delivery delivery = deliveryRepository.findByParcelParcelId(parcelId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery not assigned yet for this parcel"));

        // Receiver user if exists in DB
        User receiver = userRepository.findByMobile(delivery.getParcel().getReceiverMobile()).orElse(null);

        String chatId = "CHT" + String.format("%06d", random.nextInt(1000000));
        while (chatRepository.findByChatId(chatId).isPresent()) {
            chatId = "CHT" + String.format("%06d", random.nextInt(1000000));
        }

        Chat chat = Chat.builder()
                .chatId(chatId)
                .parcel(delivery.getParcel())
                .sender(delivery.getParcel().getSender())
                .traveler(delivery.getTraveler())
                .receiver(receiver)
                .build();
        chatRepository.save(chat);

        return mapToResponse(chat);
    }

    @Transactional(readOnly = true)
    public List<ChatResponse> getUserChats(String username) {
        User user = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found")));

        return chatRepository.findUserChats(user).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ChatMessageResponse> getChatMessages(String chatId, String username) {
        // Just verify user exists and belongs to chat
        User user = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found")));

        Chat chat = chatRepository.findByChatId(chatId)
                .orElseThrow(() -> new IllegalArgumentException("Chat not found"));

        if (!chat.getSender().getId().equals(user.getId()) &&
                !chat.getTraveler().getId().equals(user.getId()) &&
                (chat.getReceiver() == null || !chat.getReceiver().getId().equals(user.getId()))) {
            throw new org.springframework.security.access.AccessDeniedException("You are not part of this chat");
        }

        return chatMessageRepository.findByChatChatIdOrderByCreatedAtAsc(chatId).stream()
                .map(this::mapToMessageResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public ChatMessageResponse sendChatMessage(String chatId, SendMessageRequest request, String username) {
        User sender = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found")));

        Chat chat = chatRepository.findByChatId(chatId)
                .orElseThrow(() -> new IllegalArgumentException("Chat not found"));

        if (!chat.getSender().getId().equals(sender.getId()) &&
                !chat.getTraveler().getId().equals(sender.getId()) &&
                (chat.getReceiver() == null || !chat.getReceiver().getId().equals(sender.getId()))) {
            throw new org.springframework.security.access.AccessDeniedException("You are not part of this chat");
        }

        ChatMessage msg = ChatMessage.builder()
                .chat(chat)
                .sender(sender)
                .messageText(request.getMessageText())
                .isRead(false)
                .build();
        chatMessageRepository.save(msg);

        // Update chat updatedAt
        chat.setUpdatedAt(LocalDateTime.now());
        chatRepository.save(chat);

        return mapToMessageResponse(msg);
    }

    @Transactional
    public void markChatMessagesRead(String chatId, String username) {
        User user = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found")));

        List<ChatMessage> messages = chatMessageRepository.findByChatChatIdOrderByCreatedAtAsc(chatId);
        for (ChatMessage msg : messages) {
            if (!msg.getSender().getId().equals(user.getId()) && !msg.getIsRead()) {
                msg.setIsRead(true);
                chatMessageRepository.save(msg);
            }
        }
    }

    private ChatResponse mapToResponse(Chat c) {
        List<ChatMessage> messages = chatMessageRepository.findByChatChatIdOrderByCreatedAtAsc(c.getChatId());
        String lastMsgText = messages.isEmpty() ? "No messages yet" : messages.get(messages.size() - 1).getMessageText();

        return ChatResponse.builder()
                .chatId(c.getChatId())
                .parcelId(c.getParcel().getParcelId())
                .senderName(c.getSender().getDisplayName())
                .travelerName(c.getTraveler().getDisplayName())
                .receiverName(c.getReceiver() != null ? c.getReceiver().getDisplayName() : c.getParcel().getReceiverName())
                .lastMessage(lastMsgText)
                .updatedAt(c.getUpdatedAt().toString())
                .build();
    }

    private ChatMessageResponse mapToMessageResponse(ChatMessage m) {
        return ChatMessageResponse.builder()
                .id(m.getId())
                .senderId(m.getSender().getId())
                .senderName(m.getSender().getDisplayName())
                .messageText(m.getMessageText())
                .isRead(m.getIsRead())
                .createdAt(m.getCreatedAt().toString())
                .build();
    }
}
