package com.mukulzar.customercare

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.mukulzar.customercare.databinding.UserinterfaceBinding

class UserInterface : AppCompatActivity() {

    private lateinit var binding: UserinterfaceBinding
    private val database = FirebaseDatabase.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private lateinit var adapter: MessageAdapter
    private val messageList = mutableListOf<Message>()
    private var username: String = "User"

    private lateinit var notificationHelper: NotificationHelper

    private var isActivityVisible = false

    private val typingHandler = Handler(Looper.getMainLooper())
    private var typingRunnable: Runnable? = null
    private var isTyping = false

    private lateinit var pickMedia: ActivityResultLauncher<PickVisualMediaRequest>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = UserinterfaceBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val uid = auth.currentUser?.uid ?: return

        notificationHelper = NotificationHelper(this)

        setupRecyclerView(uid)

        // Register Photo Picker activity launcher
        pickMedia = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                // TEST MODE: simulate upload because Storage is disabled
                simulateImageUpload(uid, uri)
            }
        }

        database.reference.child("users").child(uid).child("username").get()
            .addOnSuccessListener { snapshot ->
                username = snapshot.value as? String ?: "User"
            }

        window.statusBarColor = android.graphics.Color.WHITE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.setSystemBarsAppearance(
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
            )
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }

        checkNotificationPermission()
        listenForMessages(uid)
        listenForAdminTyping()
        setupTypingIndicator(uid)

        binding.ivSend.setOnClickListener {
            val text = binding.etMessage.text.toString().trim()
            if (text.isNotEmpty()) {
                sendMessage(uid, text)
            }
        }

        binding.ivAttach.setOnClickListener {
            pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }

        binding.menubutton1.setOnClickListener {
            val menu = CloseConvoMenu()
            menu.showMenu(this, it, uid)
        }

        binding.ivCallUser.setOnClickListener {
            val adminPhoneNumber = "+91 "
            val intent = Intent(Intent.ACTION_DIAL).apply {
                data = Uri.parse("tel:$adminPhoneNumber")
            }
            startActivity(intent)
        }

        binding.ivProfile.setOnClickListener {
            val intent = Intent(this, ProfileScreen::class.java)
            startActivity(intent)
        }
    }

    private fun simulateImageUpload(uid: String, uri: Uri) {
        binding.progressBar.visibility = View.VISIBLE

        // Use a random public image URL for testing
        val testImageUrl = "https://picsum.photos/seed/${System.currentTimeMillis()}/400/600"

        // Log the local URI to Logcat to verify the picker is working
        Log.d("MockUpload", "Selected local photo URI: $uri")
        Log.d("MockUpload", "Simulating upload... sending mock URL: $testImageUrl")

        Handler(Looper.getMainLooper()).postDelayed({
            sendMessage(uid, "Sent an image", testImageUrl, "image")
            binding.progressBar.visibility = View.GONE
            Toast.makeText(this, "TEST MODE: Image shared via mock URL", Toast.LENGTH_SHORT).show()
        }, 1500)
    }

    override fun onResume() {
        super.onResume()
        isActivityVisible = true
        val uid = auth.currentUser?.uid ?: return
        markMessagesAsRead(uid)
    }

    override fun onPause() {
        super.onPause()
        isActivityVisible = false
        val uid = auth.currentUser?.uid ?: return
        stopTyping(uid)
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
    }

    private fun setupRecyclerView(uid: String) {
        adapter = MessageAdapter(messageList, uid)
        binding.rvMessages.layoutManager = LinearLayoutManager(this)
        binding.rvMessages.adapter = adapter
    }

    private fun setupTypingIndicator(uid: String) {
        binding.etMessage.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (!s.isNullOrEmpty() && !isTyping) {
                    setTypingStatus(uid, true)
                }
                typingRunnable?.let { typingHandler.removeCallbacks(it) }
                typingRunnable = Runnable { setTypingStatus(uid, false) }
                typingHandler.postDelayed(typingRunnable!!, 2000)
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun setTypingStatus(uid: String, typing: Boolean) {
        isTyping = typing
        database.reference.child("users").child(uid).child("typing").setValue(typing)
    }

    private fun stopTyping(uid: String) {
        typingRunnable?.let { typingHandler.removeCallbacks(it) }
        setTypingStatus(uid, false)
    }

    private fun listenForAdminTyping() {
        database.reference.child("typing").child("admin")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val typing = snapshot.value as? Boolean ?: false
                    if (typing) {
                        binding.tvAgentStatus.text = "typing..."
                        binding.tvAgentStatus.setTextColor(android.graphics.Color.parseColor("#FF9800"))
                    } else {
                        binding.tvAgentStatus.text = "Support Team"
                        binding.tvAgentStatus.setTextColor(android.graphics.Color.parseColor("#4CAF50"))
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun markMessagesAsRead(uid: String) {
        database.reference.child("chats").child(uid).child("messages")
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    for (msgSnapshot in snapshot.children) {
                        val msg = msgSnapshot.getValue(Message::class.java)
                        if (msg != null && msg.senderId != uid && !msg.read) {
                            msgSnapshot.ref.child("read").setValue(true)
                        }
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun listenForMessages(uid: String) {
        database.reference.child("chats").child(uid).child("messages")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val oldSize = messageList.size
                    messageList.clear()
                    for (msgSnapshot in snapshot.children) {
                        val msg = msgSnapshot.getValue(Message::class.java)
                        if (msg != null) messageList.add(msg)
                    }
                    adapter.notifyDataSetChanged()
                    if (messageList.isNotEmpty() && messageList.size > oldSize) {
                        val lastMsg = messageList.last()
                        if (lastMsg.senderId != uid && !isActivityVisible) {
                            notificationHelper.showChatNotification("Support Team", lastMsg.message, UserInterface::class.java)
                        }
                    }
                    if (isActivityVisible) markMessagesAsRead(uid)
                    if (messageList.isNotEmpty()) binding.rvMessages.scrollToPosition(messageList.size - 1)
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun sendMessage(uid: String, text: String, imageUrl: String? = null, type: String = "text") {
        val timestamp = System.currentTimeMillis()
        val messageData = Message(
            senderId = uid,
            message = text,
            timestamp = timestamp,
            senderName = username,
            delivered = true,
            read = false,
            imageUrl = imageUrl,
            messageType = type
        )

        database.reference.child("chats").child(uid).child("messages").push().setValue(messageData)
            .addOnSuccessListener {
                binding.etMessage.text.clear()
                stopTyping(uid)
                val userUpdate = hashMapOf(
                    "uid" to uid,
                    "username" to username,
                    "lastMessage" to if (type == "image") "Sent an image" else text,
                    "status" to "Active",
                    "timestamp" to timestamp,
                    "role" to "user"
                )
                database.reference.child("users").child(uid).updateChildren(userUpdate as Map<String, Any>)
            }
    }
}