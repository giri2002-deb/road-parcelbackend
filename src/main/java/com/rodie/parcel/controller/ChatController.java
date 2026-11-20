package com.rodie.parcel.controller;

import com.rodie.parcel.dto.*;
import com.rodie.parcel.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/chats")
@RequiredArgsConstructor
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Chat Controller", description = "APIs for delivery messaging chat rooms and chat messages exchange")
public class ChatController {

    private final ChatService chatService;

    @PostMapping
    @Operation(summary = "Create chat room for delivery", description = "Creates/starts a chat room linked to a specific parcel delivery.")
    public ResponseEntity<ChatResponse> createChat(
            @Valid @RequestBody CreateChatRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        ChatResponse response = chatService.createChat(request.getParcelId(), principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @Operation(summary = "Get user chat rooms", description = "Retrieves all chat rooms where the current user is a participant.")
    public ResponseEntity<List<ChatResponse>> getUserChats(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(chatService.getUserChats(principal.getUsername()));
    }

    @GetMapping("/{chatId}/messages")
    @Operation(summary = "Get chat room messages", description = "Retrieves message history for a specific chat room.")
    public ResponseEntity<List<ChatMessageResponse>> getChatMessages(
            @PathVariable String chatId,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(chatService.getChatMessages(chatId, principal.getUsername()));
    }

    @PostMapping("/{chatId}/messages")
    @Operation(summary = "Send chat message", description = "Sends a text message to a specific chat room.")
    public ResponseEntity<ChatMessageResponse> sendChatMessage(
            @PathVariable String chatId,
            @Valid @RequestBody SendMessageRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        ChatMessageResponse response = chatService.sendChatMessage(chatId, request, principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{chatId}/read")
    @Operation(summary = "Mark messages as read", description = "Marks all messages received in this chat room as read.")
    public ResponseEntity<ApiResponse> readChat(
            @PathVariable String chatId,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        chatService.markChatMessagesRead(chatId, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.builder()
                .success(true)
                .message("Chat messages marked as read successfully")
                .build());
    }
}
