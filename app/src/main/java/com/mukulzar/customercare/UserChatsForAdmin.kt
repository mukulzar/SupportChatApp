package com.mukulzar.customercare

import android.os.Bundle
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.mukulzar.customercare.databinding.UserchatsforadminBinding

class UserChatsForAdmin : AppCompatActivity() {

    private var backPressedTime = 0L
    private lateinit var binding: UserchatsforadminBinding


    private val database = FirebaseDatabase.getInstance()


    private lateinit var adapter: ChatListAdapter
    private val chatList = mutableListOf<ChatUser>()

    private lateinit var adminLogOutMenu: AdminLogOutMenu

    companion object {
        var isActivityVisible = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = UserchatsforadminBinding.inflate(layoutInflater)
        setContentView(binding.root)

        adminLogOutMenu = AdminLogOutMenu()

        binding.menubtnadmin.setOnClickListener {
            adminLogOutMenu.showMenu(this, it)
        }

        setupRecyclerView()


        window.statusBarColor = android.graphics.Color.WHITE

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            window.insetsController?.setSystemBarsAppearance(
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
            )
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }
        loadRealtimeData()
        
        // Clean up old messages (15 days)
        deleteOldMessages()

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (System.currentTimeMillis() - backPressedTime < 2000) {
                        finishAffinity()
                    } else {
                        Toast.makeText(
                            this@UserChatsForAdmin,
                            "Press back again to exit",
                            Toast.LENGTH_SHORT
                        ).show()
                        backPressedTime = System.currentTimeMillis()
                    }
                }
            }
        )
    }

    override fun onResume() {
        super.onResume()
        isActivityVisible = true
    }

    override fun onPause() {
        super.onPause()
        isActivityVisible = false
    }

    private fun setupRecyclerView() {
        adapter = ChatListAdapter(chatList)
        binding.rvChatList.layoutManager = LinearLayoutManager(this)
        binding.rvChatList.adapter = adapter
    }

    private fun deleteOldMessages() {
        val fifteenDaysInMillis = 15L * 24 * 60 * 60 * 1000
        val cutoffTime = System.currentTimeMillis() - fifteenDaysInMillis

        database.reference.child("chats").addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                for (userChatSnapshot in snapshot.children) {
                    val userId = userChatSnapshot.key ?: continue
                    val messagesSnapshot = userChatSnapshot.child("messages")
                    
                    var latestRemainingTimestamp = 0L
                    var latestRemainingMessage = ""
                    var hasDeletedMessages = false
                    var totalMessages = 0
                    var deletedCount = 0

                    for (messageSnapshot in messagesSnapshot.children) {
                        totalMessages++
                        val msg = messageSnapshot.getValue(Message::class.java)
                        val timestamp = msg?.timestamp ?: 0L
                        
                        if (timestamp < cutoffTime) {
                            messageSnapshot.ref.removeValue()
                            hasDeletedMessages = true
                            deletedCount++
                        } else {
                            if (timestamp > latestRemainingTimestamp) {
                                latestRemainingTimestamp = timestamp
                                latestRemainingMessage = msg?.message ?: ""
                            }
                        }
                    }

                    // If we deleted messages, update the user's lastMessage in the list
                    if (hasDeletedMessages) {
                        val userRef = database.reference.child("users").child(userId)
                        if (deletedCount == totalMessages) {
                            // All messages deleted
                            userRef.child("lastMessage").setValue("No messages yet")
                            userRef.child("timestamp").setValue(0L)
                        } else if (latestRemainingMessage.isNotEmpty()) {
                            // Some messages remain, update to the newest one
                            userRef.child("lastMessage").setValue(latestRemainingMessage)
                            userRef.child("timestamp").setValue(latestRemainingTimestamp)
                        }
                    }
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        })
    }

    private fun loadRealtimeData() {

        binding.progressBar.visibility = android.view.View.VISIBLE

        database.reference.child("users")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    binding.progressBar.visibility = android.view.View.GONE
                    
                    chatList.clear()

                    var ticketBase = 100

                    for (userSnapshot in snapshot.children) {
                        val role = userSnapshot.child("role").value as? String

                        if (role == "user") {
                            val uid = userSnapshot.key ?: continue
                            val username = userSnapshot.child("username").value as? String ?: "Unknown User"
                            val lastMsg = userSnapshot.child("lastMessage").value as? String ?: "No messages yet"
                            val status = userSnapshot.child("status").value as? String ?: "Inactive"
                            val timestamp = userSnapshot.child("timestamp").value as? Long ?: 0L

                            ticketBase++
                            val generatedTicketId = ticketBase.toString()

                            val timeString = if (timestamp > 0) {
                                val diff = System.currentTimeMillis() - timestamp
                                when {
                                    diff < 60000 -> "Just now"
                                    diff < 3600000 -> "${diff / 60000}m ago"
                                    diff < 8400000 -> "${diff / 3600000}h ago"
                                    else -> "${diff / 86400000}d ago"
                                }
                            } else "Now"

                            val chatUser = ChatUser(
                                uid = uid,
                                name = username,
                                lastMessage = lastMsg,
                                status = status,
                                time = timeString,
                                ticketId = generatedTicketId,
                                timestamp = timestamp
                            )

                            chatList.add(chatUser)
                        }
                    }

                    chatList.sortByDescending { it.timestamp }

                    adapter.notifyDataSetChanged()
                }

                override fun onCancelled(error: DatabaseError) {
                    binding.progressBar.visibility = android.view.View.GONE
                    Toast.makeText(
                        this@UserChatsForAdmin,
                        "Database Error: ${error.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            })
    }
}