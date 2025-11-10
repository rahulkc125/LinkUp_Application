package com.example.linkupapplication.models;

import java.util.Date;

public class ChatMessage {
    public String senderId, receiverId, message, dateTime;
    public Date dateObject;
    public String conversionId, conversionName, conversionImage;
    public String lastMessageSenderId;
    public int unreadCount;

    // --- Add this line ---
    public String id;
}