package com.rodie.parcel.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatResponse {
    private String chatId;
    private String parcelId;
    private String senderName;
    private String travelerName;
    private String receiverName;
    private String lastMessage;
    private String updatedAt;
}
