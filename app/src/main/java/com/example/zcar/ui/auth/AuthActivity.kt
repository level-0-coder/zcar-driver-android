package com.example.zcar.ui.auth

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.zcar.databinding.ActivityAuthBinding
import com.example.zcar.repository.UserRepository
import com.example.zcar.services.MyFirebaseMessagingService
import com.example.zcar.ui.home.DriverHomeActivity
import com.example.zcar.utils.UserUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessaging
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

class AuthActivity : AppCompatActivity() {
    private val auth = FirebaseAuth.getInstance()
    private lateinit var supabase: SupabaseClient
    val viewModel: AuthViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(0, 0, 0, imeInsets.bottom)
            insets
        }

        supabase  = UserRepository.getSupabaseClientInstance()
        lifecycleScope.launch {
            delay(1000)
//        Log.d(this.javaClass.simpleName, "onCreate: ${supabase.auth.currentSessionOrNull()}")
            if (supabase.auth.currentUserOrNull() != null) {
                viewModel.userInfoExists { exists ->
                    if (exists) {
                        FirebaseMessaging.getInstance().token
                            .addOnSuccessListener { token ->
                                UserUtils.updateUserToken(token)
                            }
                            .addOnFailureListener { exception ->
                                exception.printStackTrace()
                            }
                        startActivity(Intent(this@AuthActivity, DriverHomeActivity::class.java))
                        finish()
                    } else {
                        binding.loadingScreen.visibility = View.GONE
                        binding.authFragmentContainer.visibility = View.VISIBLE
                    }
                }
            } else {
                binding.loadingScreen.visibility = View.GONE
                binding.authFragmentContainer.visibility = View.VISIBLE
            }
        }
    }

//    override fun onStart() {
//        super.onStart()
//        displaySplashScreen()
//    }
//
//    private fun displaySplashScreen() {
//        lifecycleScope.launch {
//            delay(3.seconds)
//            Toast.makeText(this@AuthActivity, "Splash Screen Over", Toast.LENGTH_SHORT)
//                .show()
//        }
//    }
}