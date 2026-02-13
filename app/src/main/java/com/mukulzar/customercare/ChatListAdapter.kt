package com.mukulzar.customercare

import android.content.Intent
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.database.FirebaseDatabase
import com.mukulzar.customercare.databinding.ItemChatlistBinding

class ChatListAdapter(private val chatUsers: MutableList<ChatUser>) :
    RecyclerView.Adapter<ChatListAdapter.ChatViewHolder>() {

    class ChatViewHolder(val binding: ItemChatlistBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChatViewHolder {
        val binding = ItemChatlistBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ChatViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ChatViewHolder, position: Int) {
        val user = chatUsers[position]

        holder.binding.apply {
            tvCustomerName.text = user.name
            tvLastMessage.text = user.lastMessage
            tvStatus.text = user.status
            tvTime.text = user.time

            ivProfile.setName(user.name)

            root.setOnClickListener {
                val context = holder.itemView.context
                val intent = Intent(context, UserConvoForAdmin::class.java).apply {
                    putExtra("EXTRA_UID", user.uid)
                    putExtra("EXTRA_NAME", user.name)
                    putExtra("EXTRA_TICKET", user.ticketId)
                    putExtra("EXTRA_STATUS", user.status)
                }
                context.startActivity(intent)
            }

            // Long hold to delete chat
            root.setOnLongClickListener {
                showDeleteDialog(holder, user, position)
                true
            }
        }
    }

    private fun showDeleteDialog(holder: ChatViewHolder, user: ChatUser, position: Int) {
        val context = holder.itemView.context
        AlertDialog.Builder(context)
            .setTitle("Delete Chat")
            .setMessage("Are you sure you want to delete the chat with ${user.name}? This will clear all messages.")
            .setPositiveButton("Delete") { _, _ ->
                deleteChat(user, position)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteChat(user: ChatUser, position: Int) {
        val database = FirebaseDatabase.getInstance().reference
        
        // 1. Clear the messages from 'chats' node
        database.child("chats").child(user.uid).removeValue()
        
        // 2. Reset last message info in 'users' node
        val updates = hashMapOf<String, Any?>(
            "lastMessage" to "Chat deleted by Admin",
            "timestamp" to 0L,
            "status" to "Inactive"
        )
        database.child("users").child(user.uid).updateChildren(updates)
        
        // Note: The UI will update automatically because UserChatsForAdmin has a ValueEventListener
    }

    override fun getItemCount(): Int = chatUsers.size
}