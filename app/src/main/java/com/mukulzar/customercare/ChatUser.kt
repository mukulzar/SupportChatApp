package com.mukulzar.customercare

data class ChatUser(
    val uid: String = "",
    val name: String = "",
    val lastMessage: String = "",
    val status: String = "Inactive",
    val time: String = "",
    val ticketId: String = "",
    val timestamp: Long = 0L
)