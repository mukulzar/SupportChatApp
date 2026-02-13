package com.mukulzar.customercare

data class Message(
    val senderId: String = "",
    val message: String = "",
    val timestamp: Long = 0L,
    val senderName: String = "",
    val delivered: Boolean = false,
    val read: Boolean = false,
    val imageUrl: String? = null,
    val messageType: String = "text"  // "text" or "image"
)