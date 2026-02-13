package com.mukulzar.customercare

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.mukulzar.customercare.databinding.SignupscreenBinding
import java.util.*

class SignUpScreen : AppCompatActivity() {

    private lateinit var binding: SignupscreenBinding
    private lateinit var auth: FirebaseAuth

    private val database = FirebaseDatabase.getInstance().getReference("users")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = SignupscreenBinding.inflate(layoutInflater)
        setContentView(binding.root)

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

        binding.btnSignIn.setOnClickListener {
            val intent = Intent(this, CredsInsertionUser::class.java)
            startActivity(intent)
            finish()
        }

        // Setup Date Picker for DOB
        binding.etDOB.setOnClickListener {
            val calendar = Calendar.getInstance()
            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH)
            val day = calendar.get(Calendar.DAY_OF_MONTH)

            val datePickerDialog = DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
                val date = String.format("%02d/%02d/%d", selectedDay, selectedMonth + 1, selectedYear)
                binding.etDOB.setText(date)
            }, year, month, day)
            datePickerDialog.show()
        }

        // Setup Time Picker for Birth Time (Standard picker only does HH:mm, user can append SS if needed)
        binding.etBirthTime.setOnClickListener {
            val calendar = Calendar.getInstance()
            val hour = calendar.get(Calendar.HOUR_OF_DAY)
            val minute = calendar.get(Calendar.MINUTE)

            val timePickerDialog = TimePickerDialog(this, { _, selectedHour, selectedMinute ->
                // Appending :00 for seconds as default, user can edit if they want specific seconds
                val time = String.format("%02d:%02d:00", selectedHour, selectedMinute)
                binding.etBirthTime.setText(time)
            }, hour, minute, true)
            timePickerDialog.show()
        }

        // Register the phone edit text with country code picker
        binding.ccp.registerCarrierNumberEditText(binding.etPhone)

        binding.btnSignUpGG.setOnClickListener {

            val username = binding.etUsername.text.toString().trim()
            val email = binding.etEmail.text.toString().trim()
            val phone = binding.etPhone.text.toString().trim()
            val dob = binding.etDOB.text.toString().trim()
            val birthTime = binding.etBirthTime.text.toString().trim()
            val birthPlace = binding.etBirthPlace.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()
            val rePassword = binding.etRePassword.text.toString().trim()


            if (username.isEmpty() || email.isEmpty() || phone.isEmpty() || dob.isEmpty() || 
                birthTime.isEmpty() || birthPlace.isEmpty() || password.isEmpty() || rePassword.isEmpty()) {
                Toast.makeText(this, "Please fill all the fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Validate phone number length and format based on country
            if (!binding.ccp.isValidFullNumber) {
                binding.tilPhone.error = "Invalid phone number for ${binding.ccp.selectedCountryName}"
                return@setOnClickListener
            } else {
                binding.tilPhone.error = null
            }

            if (password != rePassword) {
                Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (password.length < 6) {
                Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT)
                    .show()
                return@setOnClickListener
            }

            // Get full phone number with country code
            val fullPhone = binding.ccp.fullNumberWithPlus


            binding.btnSignUpGG.isEnabled = false

            auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this) { task ->
                    if (task.isSuccessful) {
                        val userId = auth.currentUser?.uid

                        val userMap = hashMapOf(
                            "uid" to userId,
                            "username" to username,
                            "email" to email,
                            "phone" to fullPhone,
                            "dob" to dob,
                            "birthTime" to birthTime,
                            "birthPlace" to birthPlace,
                            "role" to "user"
                        )

                        if (userId != null) {
                            database.child(userId).setValue(userMap)
                                .addOnCompleteListener { dbTask ->
                                    binding.btnSignUpGG.isEnabled = true

                                    if (dbTask.isSuccessful) {
                                        auth.signOut()

                                        Toast.makeText(
                                            this,
                                            "Sign up successful! Please log in.",
                                            Toast.LENGTH_SHORT
                                        ).show()

                                        val intent = Intent(this, CredsInsertionUser::class.java)
                                        intent.flags =
                                            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                                        startActivity(intent)
                                        finish()
                                    } else {
                                        Toast.makeText(
                                            this,
                                            "Database Error: ${dbTask.exception?.message}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                        }
                    } else {
                        binding.btnSignUpGG.isEnabled = true
                        val errorMessage = task.exception?.message ?: "Sign up failed"
                        Toast.makeText(this, errorMessage, Toast.LENGTH_LONG).show()
                    }
                }
        }
    }
}