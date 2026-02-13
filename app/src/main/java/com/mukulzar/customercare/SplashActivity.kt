package com.mukulzar.customercare

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class SplashActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private val database = FirebaseDatabase.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_splash)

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

        auth = FirebaseAuth.getInstance()

        val currentUser = auth.currentUser

        if (currentUser != null) {
            checkUserRoleAndRedirect(currentUser.uid)
        } else {
            startActivity(Intent(this, LoginScreen::class.java))
            finish()
        }
    }

    private fun checkUserRoleAndRedirect(uid: String) {
        database.reference.child("users").child(uid).child("role").get()
            .addOnSuccessListener { snapshot ->
                val role = snapshot.value as? String

                val intent = when (role) {
                    "admin" -> Intent(this, UserChatsForAdmin::class.java)
                    "user" -> Intent(this, UserInterface::class.java)
                    else -> Intent(this, LoginScreen::class.java)
                }

                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
            .addOnFailureListener {
                startActivity(Intent(this, LoginScreen::class.java))
                finish()
            }
    }
}