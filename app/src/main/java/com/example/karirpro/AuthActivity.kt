package com.example.karirpro

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.transition.TransitionManager
import android.util.Patterns
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.karirpro.databinding.ActivityAuthBinding

class AuthActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAuthBinding
    private var isRegisterMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("KarirProAuth", Context.MODE_PRIVATE)
        if (prefs.getBoolean("is_logged_in", false)) {
            val savedName = prefs.getString("user_name", "Kandidat") ?: "Kandidat"
            navigateToDashboard(savedName)
            return
        }

        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupListeners()
    }

    private fun setupListeners() {
        binding.toggleAuthMode.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            TransitionManager.beginDelayedTransition(binding.cardAuthForm)
            isRegisterMode = (checkedId == R.id.btnTabRegister)

            if (isRegisterMode) {
                binding.tilFullName.visibility = View.VISIBLE
                binding.tvForgotPassword.visibility = View.GONE
                binding.btnSubmitAuth.text = "Buat Akun Baru"
                binding.tvAuthSubtitle.text = "Daftar gratis dan lamar pekerjaan dalam hitungan detik"
            } else {
                binding.tilFullName.visibility = View.GONE
                binding.tvForgotPassword.visibility = View.VISIBLE
                binding.btnSubmitAuth.text = "Masuk Sekarang"
                binding.tvAuthSubtitle.text = "Masuk untuk menemukan peluang karier impianmu"
            }
        }

        binding.btnSubmitAuth.setOnClickListener {
            handleEmailPasswordAuth()
        }

        binding.tvForgotPassword.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                binding.tilEmail.error = "Masukkan email valid untuk reset sandi"
                return@setOnClickListener
            }
            binding.tilEmail.error = null
            showToast("Tautan reset kata sandi dikirim ke $email")
        }

        binding.btnGoogleSignIn.setOnClickListener {
            saveSessionAndEnter("Kandidat Google")
        }

        binding.btnFacebookSignIn.setOnClickListener {
            saveSessionAndEnter("Kandidat Facebook")
        }
    }

    private fun handleEmailPasswordAuth() {
        val fullName = binding.etFullName.text.toString().trim()
        val email = binding.etEmail.text.toString().trim()
        val password = binding.etPassword.text.toString().trim()

        binding.tilFullName.error = null
        binding.tilEmail.error = null
        binding.tilPassword.error = null

        if (isRegisterMode && fullName.length < 3) {
            binding.tilFullName.error = "Nama minimal 3 karakter"
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmail.error = "Format email tidak valid"
            return
        }
        if (password.length < 6) {
            binding.tilPassword.error = "Kata sandi minimal 6 karakter"
            return
        }

        val prefs = getSharedPreferences("KarirProAuth", Context.MODE_PRIVATE)

        if (isRegisterMode) {
            prefs.edit()
                .putString("registered_name", fullName)
                .putString("registered_email", email)
                .putString("registered_password", password)
                .apply()

            showToast("Akun berhasil dibuat!")
            saveSessionAndEnter(fullName)
        } else {
            val regEmail = prefs.getString("registered_email", null)
            val regPass = prefs.getString("registered_password", null)
            val regName = prefs.getString("registered_name", null)

            if (regEmail != null && (email != regEmail || password != regPass)) {
                binding.tilPassword.error = "Email atau kata sandi tidak sesuai"
                return
            }

            val displayName = regName ?: email.substringBefore("@").replaceFirstChar { it.uppercase() }
            saveSessionAndEnter(displayName)
        }
    }

    private fun saveSessionAndEnter(userName: String) {
        getSharedPreferences("KarirProAuth", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("is_logged_in", true)
            .putString("user_name", userName)
            .apply()

        navigateToDashboard(userName)
    }

    private fun navigateToDashboard(userName: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra("USER_NAME", userName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    private fun showToast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}