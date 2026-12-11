package com.example.zcar.ui.home

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContentProviderCompat.requireContext
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.Navigation.findNavController
import androidx.navigation.findNavController
import androidx.navigation.fragment.NavHostFragment
import com.bumptech.glide.Glide
import com.example.zcar.R
import com.example.zcar.databinding.ActivityDriverHomeBinding
import com.example.zcar.databinding.DrawerHeaderBinding
import com.example.zcar.models.DriverInfo
import com.example.zcar.repository.UserRepository
import com.example.zcar.ui.auth.AuthActivity
import com.example.zcar.utils.TimeUtils.getYears
import com.example.zcar.utils.UrlUtils
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import org.maplibre.android.WellKnownTileServer

class DriverHomeActivity : AppCompatActivity() {
    private lateinit var navController: NavController
    private val auth = FirebaseAuth.getInstance()
    private lateinit var binding: ActivityDriverHomeBinding
    private val supabase = UserRepository.getSupabaseClientInstance()

    private val viewModel: HomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)


        binding = ActivityDriverHomeBinding.inflate(layoutInflater)
        enableEdgeToEdge()
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.appbarLayout) { v, insets ->
            val statusBar = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val systemInsets = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(
                0,
                systemInsets.top,
                0,
                0
            )
//            Log.d(
//                this.javaClass.simpleName,
//                "onCreate: ${statusBar.top / resources.displayMetrics.density}dp"
//            )
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.mapFragmentContainer) { v, insets ->
            val statusBar = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val systemInsets = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(
                0,
                0,
                0,
                imeInsets.bottom
            )
//            Log.d(
//                this.javaClass.simpleName,
//                "onCreate: ${statusBar.top / resources.displayMetrics.density}dp"
//            )
            insets
        }

        binding.root.addDrawerListener(object : DrawerLayout.DrawerListener {
            override fun onDrawerSlide(p0: View, p1: Float) {
                val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                imm.hideSoftInputFromWindow(currentFocus?.windowToken, 0)
                currentFocus?.clearFocus()
            }

            override fun onDrawerOpened(drawerView: View) {}

            override fun onDrawerClosed(p0: View) {}

            override fun onDrawerStateChanged(p0: Int) {}

        })

        setSupportActionBar(binding.homeToolbar as Toolbar)
        val toggleMenuButton = ActionBarDrawerToggle(
            this,
            binding.root,
            binding.homeToolbar as Toolbar,
            R.string.nav_drawer_open_desc,
            R.string.nav_drawer_close_desc
        )
        binding.root.addDrawerListener(toggleMenuButton)
        toggleMenuButton.syncState()
        toggleMenuButton.drawerArrowDrawable.color = getColor(R.color.white)


        viewModel.driver.observe(this) { driverInfo ->
            driverInfo?.let { bindDriverInfoToDrawer(it) }
        }

        viewModel.getDriverInfo()
//        navController = findNavController(R.id.mapFragmentContainer)
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.mapFragmentContainer) as NavHostFragment

        navController = navHostFragment.navController
// This is for using app:menu and menu.xml
//        binding.navDrawer.setCheckedItem(R.id.homeItem)
//        binding.navDrawer.setNavigationItemSelectedListener { menuItem ->
//            when (menuItem.itemId) {
//                R.id.homeItem ->{
//                    binding.root.closeDrawer(GravityCompat.START)
//                }
//                R.id.signOutItem -> {
//                    MaterialAlertDialogBuilder(this)
//                        .setTitle("Do you want to sign out?")
//                        .setPositiveButton("Yes") { dialog, _ ->
//                            auth.signOut()
//                            startActivity(Intent(this, AuthActivity::class.java))
//                            finish()
//                        }
//                        .setNegativeButton("No") { dialog, _ ->
//                            binding.navDrawer.setCheckedItem(R.id.homeItem)
//                            dialog.dismiss()
//                        }
//                        .show()
//                    binding.root.closeDrawer(GravityCompat.START)
//                    return@setNavigationItemSelectedListener true
//                }
//            }
//            return@setNavigationItemSelectedListener true
//        }
        onBackPressedDispatcher.addCallback(this) {
            if (binding.root.isDrawerOpen(GravityCompat.START)) {
                binding.root.closeDrawer(GravityCompat.START)
            } else {
//                onBackPressedDispatcher.onBackPressed()
                finish()
            }
        }

        binding.homeItem.isSelected = true
        binding.homeItem.setOnClickListener {
            binding.homeItem.isSelected = true
            binding.homeToolbar.title = getString(R.string.app_name)
            navController.navigate(R.id.mapFragment)
            binding.root.closeDrawer(GravityCompat.START)
        }
        binding.logoutItem.setOnClickListener {
            binding.homeItem.isSelected = false
            binding.logoutItem.isSelected = true

            MaterialAlertDialogBuilder(this)
                .setTitle("Do you want to sign out?")
                .setPositiveButton("Yes") { dialog, _ ->
//                    auth.signOut()
                    lifecycleScope.launch {
                        viewModel.logout()
                            .onSuccess {
                                startActivity(
                                    Intent(
                                        this@DriverHomeActivity,
                                        AuthActivity::class.java
                                    )
                                )
                                finish()
                            }
                            .onFailure {
                                Snackbar.make(
                                    binding.root,
                                    "Cannot Logout Now, Try Again Later!",
                                    Snackbar.LENGTH_SHORT
                                ).show()
                            }
                    }
                }
                .setNegativeButton("No") { dialog, _ ->
                    binding.homeItem.isSelected = true
                    binding.logoutItem.isSelected = false
                    dialog.dismiss()
                }
                .show()
            binding.root.closeDrawer(GravityCompat.START)
        }

        binding.headerLayout.profileImage.setOnClickListener {
            binding.homeItem.isSelected = false
            binding.homeToolbar.title = "Profile"
            navController.navigate(R.id.profileFragment)
            binding.root.closeDrawer(GravityCompat.START)
        }
    }

    private fun bindDriverInfoToDrawer(driverInfo: DriverInfo) {
        val headerBinding = binding.headerLayout
        //            val header = binding.navDrawer.getHeaderView(0)
        //            val headerBinding = DrawerHeaderBinding.bind(header)


        driverInfo.profileUrl?.let { profileUrl ->
            urlImageHandler(profileUrl, headerBinding.profileImage)
        }

        val fullname = "${driverInfo.firstName} ${driverInfo.lastName}"
        val vehicleDetails =
            "${driverInfo.vehicle!!.vehicleModel} - ${driverInfo.vehicle!!.vehicleNumber}"
        val rides = driverInfo.trips.toString()
        val rating = "%.1f".format(driverInfo.rating)
        val years = "%.1f".format(getYears(driverInfo.doj, System.currentTimeMillis()))

        headerBinding.fullname.text = fullname
        headerBinding.vehicleDetails.text = vehicleDetails
        headerBinding.rides.text = rides
        headerBinding.rating.text = rating
        headerBinding.yearsExperience.text = years
    }

    private fun urlImageHandler(url: String, imageView: ImageView) {
        val profileFile = UrlUtils.getProfileCacheFile(url, this)
        if (profileFile.exists()) {
            imageView.setImageURI(Uri.fromFile(profileFile))
            return
        }

        viewModel.downloadUrl(
            url = url,
            file = profileFile,
            onComplete = {
                imageView.setImageURI(Uri.fromFile(profileFile))
            }
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        viewModel.driverOffline()
    }
}