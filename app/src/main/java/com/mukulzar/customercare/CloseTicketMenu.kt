package com.mukulzar.customercare

import android.content.Context
import android.view.View
import android.widget.Toast
import androidx.appcompat.widget.PopupMenu
import com.google.firebase.database.FirebaseDatabase

class CloseTicketMenu {

    private fun updateTicketStatus(userUid: String, status: String, message: String) {
        val database = FirebaseDatabase.getInstance()
        val timestamp = System.currentTimeMillis()

        val statusUpdate = mapOf(
            "status" to status,
            "lastMessage" to message
        )
        database.reference.child("users").child(userUid).updateChildren(statusUpdate)

        if (status == "Closed") {
            val closeMsg = Message(
                senderId = "SYSTEM",
                message = "CONVO_CLOSED",
                timestamp = timestamp,
                senderName = "System"
            )
            database.reference.child("chats").child(userUid).child("messages").push().setValue(closeMsg)
        }
    }

    fun showMenu(context: Context, view: View, userUid: String) {
        val pop = PopupMenu(context, view)
        pop.inflate(R.menu.menu_admin_chat)

        pop.setOnMenuItemClickListener {
            when (it.itemId) {
                R.id.menu_close_ticket -> {
                    updateTicketStatus(userUid, "Closed", "Conversation Closed")
                    Toast.makeText(context, "Ticket Closed", Toast.LENGTH_SHORT).show()
                    true
                }
                R.id.menu_mark_pending -> {
                    updateTicketStatus(userUid, "Pending", "Ticket marked as Pending")
                    Toast.makeText(context, "Ticket Marked as Pending", Toast.LENGTH_SHORT).show()
                    true
                }
                else -> false
            }
        }

        try {
            val fieldMpopup = PopupMenu::class.java.getDeclaredField("mPopup")
            fieldMpopup.isAccessible = true
            val mPopup = fieldMpopup.get(pop)
            mPopup.javaClass
                .getDeclaredMethod("setForceShowIcon", Boolean::class.java)
                .invoke(mPopup, true)
        } catch (e: Exception) {
        }

        pop.show()
    }
}
