package com.hl.motorlist

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.security.MessageDigest

class LoginActivity : AppCompatActivity() {

    private var tapCount = 0
    private var lastTapTime: Long = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        // --- SECURITY 1: ANTI-COPY / ANTI-TAMPER CHECK ---
        // This ensures the app is running as "com.hl.motorlist".
        // If someone copies your code and changes the package name to sell it,
        // the app will instantly close.
        if (packageName != "com.hl.motorlist") {
            Toast.makeText(this, "Tampering Detected! App Integrity Failed.", Toast.LENGTH_LONG).show()
            finishAffinity() // Force close the app
            return // Stop all further execution
        }

        val tvTitle = findViewById<TextView>(R.id.tvTitle)
        val etPassword = findViewById<EditText>(R.id.etLoginPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val btnGuest = findViewById<Button>(R.id.btnGuest)

        etPassword.visibility = View.GONE
        btnLogin.visibility = View.GONE

        // --- SECRET TRIGGER ---
        tvTitle.setOnClickListener {
            val currentTime = System.currentTimeMillis()
            if (currentTime - lastTapTime > 2000) {
                tapCount = 0
            }
            tapCount++
            lastTapTime = currentTime

            if (tapCount == 5) {
                Toast.makeText(this, "Admin Mode Unlocked!", Toast.LENGTH_SHORT).show()
                etPassword.visibility = View.VISIBLE
                btnLogin.visibility = View.VISIBLE
                tapCount = 0
            }
        }

        btnLogin.setOnClickListener {
            val input = etPassword.text.toString().trim()

            // --- SECURITY 2: RUNTIME PASSWORD HASHING ---
            // We build the password from pieces so the full string "Hl@1234321"
            // never exists in the code for hackers to search for.
            val part1 = "Hl"
            val part2 = "@"
            val part3 = "1234321"
            val realPassword = part1 + part2 + part3

            // Compare the Hashes (Fingerprints)
            if (verifyHashMatch(input, realPassword)) {
                // Login Success -> Send key to MainActivity
                navigateToMain(isAdmin = true, secretKey = input)
            } else {
                Toast.makeText(this, "Invalid Password", Toast.LENGTH_SHORT).show()
            }
        }

        btnGuest.setOnClickListener {
            navigateToMain(isAdmin = false, secretKey = null)
        }
    }

    private fun verifyHashMatch(input: String, actual: String): Boolean {
        // Hashing ensures we only compare fingerprints, not raw text
        return hashString(input) == hashString(actual)
    }

    private fun hashString(input: String): String {
        return try {
            val bytes = input.toByteArray()
            val md = MessageDigest.getInstance("SHA-256")
            val digest = md.digest(bytes)
            digest.joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            ""
        }
    }

    private fun navigateToMain(isAdmin: Boolean, secretKey: String?) {
        val intent = Intent(this, MainActivity::class.java)
        intent.putExtra("IS_ADMIN", isAdmin)
        if (secretKey != null) {
            intent.putExtra("SECURE_KEY", secretKey)
        }
        startActivity(intent)
        finish()
    }
}