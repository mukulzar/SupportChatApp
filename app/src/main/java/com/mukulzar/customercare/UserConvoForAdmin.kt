package com.mukulzar.customercare

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.Editable
import android.text.TextWatcher
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.storage.FirebaseStorage
import com.mukulzar.customercare.databinding.UserconvoforadminBinding
import java.util.UUID

class UserConvoForAdmin : AppCompatActivity() {

    private lateinit var binding: UserconvoforadminBinding
    private val database = FirebaseDatabase.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val storage = FirebaseStorage.getInstance()

    private lateinit var adapter: MessageAdapter
    private val messageList = mutableListOf<Message>()
    private var adminName: String = "Admin"
    private var userPhoneNumber: String? = null

    private lateinit var notificationHelper: NotificationHelper

    private val typingHandler = Handler(Looper.getMainLooper())
    private var typingRunnable: Runnable? = null
    private var isTyping = false
    private var currentUserUid: String? = null

    companion object {
        var isActivityVisible = false
        var currentChattingWithUid: String? = null
    }

    // Image picker launcher
    private val imagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val imageUri = result.data?.data
            if (imageUri != null) {
                uploadImage(imageUri)
            }
        }
    }

    // Permission launcher for reading images
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            openImagePicker()
        } else {
            Toast.makeText(this, "Permission denied to read images", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = UserconvoforadminBinding.inflate(layoutInflater)
        setContentView(binding.root)

        notificationHelper = NotificationHelper(this)

        // Status Bar Settings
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

        val userName = intent.getStringExtra("EXTRA_NAME") ?: "Unknown User"
        val ticketId = intent.getStringExtra("EXTRA_TICKET") ?: "0000"
        val userUid = intent.getStringExtra("EXTRA_UID") ?: return
        val adminUid = auth.currentUser?.uid ?: return

        currentUserUid = userUid

        binding.tvCustomerName.text = userName

        binding.ivCustomerProfile.setName(userName)

        // Open User Profile
        binding.ivCustomerProfile.setOnClickListener {
            val intent = Intent(this, ProfileScreen::class.java)
            intent.putExtra("EXTRA_UID", userUid)
            startActivity(intent)
        }

        // Fetch User Phone Number
        database.reference.child("users").child(userUid).child("phone").get()
            .addOnSuccessListener { snapshot ->
                userPhoneNumber = snapshot.value as? String
            }

        database.reference.child("users").child(userUid).child("status")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val currentStatus = snapshot.value as? String ?: "Active"
                    binding.tvTicketId.text = "Ticket #$ticketId • $currentStatus"
                }
                override fun onCancelled(error: DatabaseError) {}
            })

        listenForUserTyping(userUid, ticketId)

        database.reference.child("users").child(adminUid).child("username").get()
            .addOnSuccessListener { snapshot ->
                adminName = snapshot.value as? String ?: "Admin"
            }

        setupRecyclerView(adminUid)
        listenForMessages(userUid, adminUid, userName, ticketId)

        setupTypingIndicator()

        // Send text message
        binding.ivSend.setOnClickListener {
            val text = binding.etMessage.text.toString().trim()
            if (text.isNotEmpty()) {
                sendMessage(userUid, adminUid, text)
            }
        }

        // Attach image button
        binding.ivAttach1.setOnClickListener {
            checkImagePermissionAndPick()
        }

        binding.ivBack.setOnClickListener { finish() }

        binding.menubutton2.setOnClickListener {
            val menu = CloseTicketMenu()
            menu.showMenu(this, it, userUid)
        }

        binding.ivCallAdmin.setOnClickListener {
            if (!userPhoneNumber.isNullOrEmpty()) {
                val intent = Intent(Intent.ACTION_DIAL).apply {
                    data = Uri.parse("tel:$userPhoneNumber")
                }
                startActivity(intent)
            } else {
                Toast.makeText(this, "User phone number not available", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isActivityVisible = true
        currentChattingWithUid = intent.getStringExtra("EXTRA_UID")

        val userUid = intent.getStringExtra("EXTRA_UID") ?: return
        markUserMessagesAsRead(userUid)
    }

    override fun onPause() {
        super.onPause()
        isActivityVisible = false
        currentChattingWithUid = null

        stopTyping()
    }

    private fun checkImagePermissionAndPick() {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                // Android 13+
                if (ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.READ_MEDIA_IMAGES
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    openImagePicker()
                } else {
                    permissionLauncher.launch(Manifest.permission.READ_MEDIA_IMAGES)
                }
            }
            else -> {
                // Below Android 13
                if (ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.READ_EXTERNAL_STORAGE
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    openImagePicker()
                } else {
                    permissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                }
            }
        }
    }

    private fun openImagePicker() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        intent.type = "image/*"
        imagePickerLauncher.launch(intent)
    }

    private fun uploadImage(imageUri: Uri) {
        val userUid = intent.getStringExtra("EXTRA_UID") ?: return
        val adminUid = auth.currentUser?.uid ?: return

        // Show progress
        binding.progressBar.visibility = android.view.View.VISIBLE
        binding.ivAttach1.isEnabled = false

        // Create unique filename
        val filename = "chat_images/${userUid}/${UUID.randomUUID()}.jpg"
        val storageRef = storage.reference.child(filename)

        storageRef.putFile(imageUri)
            .addOnSuccessListener { taskSnapshot ->
                // Get download URL
                storageRef.downloadUrl.addOnSuccessListener { downloadUri ->
                    binding.progressBar.visibility = android.view.View.GONE
                    binding.ivAttach1.isEnabled = true

                    // Send image message
                    sendImageMessage(userUid, adminUid, downloadUri.toString())
                }.addOnFailureListener { e ->
                    binding.progressBar.visibility = android.view.View.GONE
                    binding.ivAttach1.isEnabled = true
                    Toast.makeText(this, "Failed to get image URL: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
            .addOnFailureListener { e ->
                binding.progressBar.visibility = android.view.View.GONE
                binding.ivAttach1.isEnabled = true
                Toast.makeText(this, "Failed to upload image: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun sendImageMessage(userUid: String, adminUid: String, imageUrl: String) {
        val timestamp = System.currentTimeMillis()
        val caption = binding.etMessage.text.toString().trim()

        val messageData = Message(
            senderId = adminUid,
            message = caption,
            timestamp = timestamp,
            senderName = adminName,
            delivered = true,
            read = false,
            imageUrl = imageUrl,
            messageType = "image"
        )

        val messageRef = database.reference.child("chats").child(userUid).child("messages").push()
        messageRef.setValue(messageData)
            .addOnSuccessListener {
                binding.etMessage.text.clear()
                stopTyping()

                val lastMessageText = if (caption.isNotEmpty()) "Admin: 📷 $caption" else "Admin: 📷 Photo"

                val userUpdate = hashMapOf(
                    "lastMessage" to lastMessageText,
                    "timestamp" to timestamp
                )
                database.reference.child("users").child(userUid).updateChildren(userUpdate as Map<String, Any>)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to send image: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun setupRecyclerView(adminUid: String) {
        adapter = MessageAdapter(messageList, adminUid)
        binding.rvMessages.layoutManager = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        binding.rvMessages.adapter = adapter
    }

    private fun setupTypingIndicator() {
        binding.etMessage.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (!s.isNullOrEmpty() && !isTyping) {
                    setTypingStatus(true)
                }

                typingRunnable?.let { typingHandler.removeCallbacks(it) }
                typingRunnable = Runnable {
                    setTypingStatus(false)
                }
                typingHandler.postDelayed(typingRunnable!!, 2000)
            }

            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun setTypingStatus(typing: Boolean) {
        isTyping = typing
        database.reference.child("typing").child("admin").setValue(typing)
    }

    private fun stopTyping() {
        typingRunnable?.let { typingHandler.removeCallbacks(it) }
        setTypingStatus(false)
    }

    private fun listenForUserTyping(userUid: String, ticketId: String) {
        database.reference.child("users").child(userUid).child("typing")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val typing = snapshot.value as? Boolean ?: false

                    if (typing) {
                        binding.tvTicketId.text = "typing..."
                        binding.tvTicketId.setTextColor(android.graphics.Color.parseColor("#FF9800"))
                    } else {
                        database.reference.child("users").child(userUid).child("status").get()
                            .addOnSuccessListener { statusSnapshot ->
                                val currentStatus = statusSnapshot.value as? String ?: "Active"
                                binding.tvTicketId.text = "Ticket #$ticketId • $currentStatus"
                                binding.tvTicketId.setTextColor(android.graphics.Color.parseColor("#757575"))
                            }
                    }
                }

                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun markUserMessagesAsRead(userUid: String) {
        val adminUid = auth.currentUser?.uid ?: return

        database.reference.child("chats").child(userUid).child("messages")
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    for (msgSnapshot in snapshot.children) {
                        val msg = msgSnapshot.getValue(Message::class.java)

                        if (msg != null && msg.senderId != adminUid && !msg.read) {
                            msgSnapshot.ref.child("read").setValue(true)
                        }
                    }
                }

                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun listenForMessages(userUid: String, adminUid: String, userName: String, ticketId: String) {
        binding.progressBar.visibility = android.view.View.VISIBLE

        database.reference.child("chats").child(userUid).child("messages")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    binding.progressBar.visibility = android.view.View.GONE

                    val oldSize = messageList.size
                    val newMessages = mutableListOf<Message>()

                    for (msgSnapshot in snapshot.children) {
                        val msg = msgSnapshot.getValue(Message::class.java)
                        if (msg != null) {
                            newMessages.add(msg)
                        }
                    }

                    val isFirstLoad = messageList.isEmpty() && oldSize == 0

                    messageList.clear()
                    messageList.addAll(newMessages)
                    adapter.notifyDataSetChanged()

                    if (!isFirstLoad && messageList.size > oldSize) {
                        val lastMsg = messageList.last()

                        if (lastMsg.senderId != adminUid && !isActivityVisible) {
                            val extras = mapOf(
                                "EXTRA_UID" to userUid,
                                "EXTRA_NAME" to userName,
                                "EXTRA_TICKET" to ticketId
                            )

                            val notificationText = if (lastMsg.messageType == "image") {
                                if (lastMsg.message.isNotEmpty()) "📷 ${lastMsg.message}" else "📷 Photo"
                            } else {
                                lastMsg.message
                            }

                            notificationHelper.showChatNotification(
                                "New Message from $userName",
                                notificationText,
                                UserConvoForAdmin::class.java,
                                extras
                            )
                        }
                    }

                    if (isActivityVisible) {
                        markUserMessagesAsRead(userUid)
                    }

                    if (messageList.isNotEmpty()) {
                        binding.rvMessages.scrollToPosition(messageList.size - 1)
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    binding.progressBar.visibility = android.view.View.GONE
                }
            })
    }

    private fun sendMessage(userUid: String, adminUid: String, text: String) {
        val timestamp = System.currentTimeMillis()

        val messageData = Message(
            senderId = adminUid,
            message = text,
            timestamp = timestamp,
            senderName = adminName,
            delivered = true,
            read = false,
            messageType = "text"
        )

        val messageRef = database.reference.child("chats").child(userUid).child("messages").push()
        messageRef.setValue(messageData)
            .addOnSuccessListener {
                binding.etMessage.text.clear()

                stopTyping()

                val userUpdate = hashMapOf(
                    "lastMessage" to "Admin: $text",
                    "timestamp" to timestamp
                )
                database.reference.child("users").child(userUid).updateChildren(userUpdate as Map<String, Any>)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to send: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }
}