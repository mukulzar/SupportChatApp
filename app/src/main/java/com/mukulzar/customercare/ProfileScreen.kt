package com.mukulzar.customercare

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.mukulzar.customercare.databinding.ProfileScreenBinding
import java.util.Calendar

class ProfileScreen : AppCompatActivity() {

    private lateinit var binding: ProfileScreenBinding
    private val auth = FirebaseAuth.getInstance()
    private val database = FirebaseDatabase.getInstance().getReference("users")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ProfileScreenBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val currentUserId = auth.currentUser?.uid
        val targetUserId = intent.getStringExtra("EXTRA_UID") ?: currentUserId

        if (targetUserId == null) {
            finish()
            return
        }

        val isOwnProfile = targetUserId == currentUserId
        
        // UI adjustments for view-only mode
        if (!isOwnProfile) {
            binding.tvProfileTitle.text = "User Profile"
            binding.etUsername.isEnabled = false
            binding.etDOB.isClickable = false
            binding.etBirthTime.isClickable = false
            binding.btnSave.visibility = View.GONE
        } else {
            // Set up pickers for own profile
            binding.etDOB.setOnClickListener { showDatePicker() }
            binding.etBirthTime.setOnClickListener { showTimePicker() }
        }

        loadUserData(targetUserId)

        binding.btnSave.setOnClickListener {
            saveUserData(targetUserId)
        }
    }

    private fun showDatePicker() {
        val calendar = Calendar.getInstance()
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH)
        val day = calendar.get(Calendar.DAY_OF_MONTH)

        val datePickerDialog = DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
            val dob = "${selectedDay}/${selectedMonth + 1}/${selectedYear}"
            binding.etDOB.setText(dob)
        }, year, month, day)

        datePickerDialog.show()
    }

    private fun showTimePicker() {
        val calendar = Calendar.getInstance()
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)

        val timePickerDialog = TimePickerDialog(this, { _, selectedHour, selectedMinute ->
            val time = String.format("%02d:%02d", selectedHour, selectedMinute)
            binding.etBirthTime.setText(time)
        }, hour, minute, true)

        timePickerDialog.show()
    }

    private fun loadUserData(userId: String) {
        binding.progressBar.visibility = View.VISIBLE
        database.child(userId).get().addOnSuccessListener { snapshot ->
            binding.progressBar.visibility = View.GONE
            if (snapshot.exists()) {
                binding.etUsername.setText(snapshot.child("username").value?.toString() ?: "")
                binding.etEmail.setText(snapshot.child("email").value?.toString() ?: "")
                binding.etPhone.setText(snapshot.child("phone").value?.toString() ?: "")
                binding.etDOB.setText(snapshot.child("dob").value?.toString() ?: "")
                binding.etBirthTime.setText(snapshot.child("birthTime").value?.toString() ?: "")
                binding.etBirthPlace.setText(snapshot.child("birthPlace").value?.toString() ?: "")
            }
        }.addOnFailureListener {
            binding.progressBar.visibility = View.GONE
            Toast.makeText(this, "Failed to load data", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveUserData(userId: String) {
        val username = binding.etUsername.text.toString().trim()
        val dob = binding.etDOB.text.toString().trim()
        val birthTime = binding.etBirthTime.text.toString().trim()

        if (username.isEmpty()) {
            Toast.makeText(this, "Username cannot be empty", Toast.LENGTH_SHORT).show()
            return
        }

        val updates = hashMapOf<String, Any>(
            "username" to username,
            "dob" to dob,
            "birthTime" to birthTime
        )

        binding.progressBar.visibility = View.VISIBLE
        database.child(userId).updateChildren(updates).addOnCompleteListener { task ->
            binding.progressBar.visibility = View.GONE
            if (task.isSuccessful) {
                Toast.makeText(this, "Profile updated successfully", Toast.LENGTH_SHORT).show()
                finish()
            } else {
                Toast.makeText(this, "Update failed: ${task.exception?.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }
}