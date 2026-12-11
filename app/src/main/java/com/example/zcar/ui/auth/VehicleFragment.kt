package com.example.zcar.ui.auth

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.activityViewModels
import com.example.zcar.R
import com.example.zcar.databinding.FragmentVehicleBinding
import com.example.zcar.models.VehicleInfo
import com.example.zcar.models.VehicleType
import com.example.zcar.ui.home.DriverHomeActivity
import com.example.zcar.utils.UserUtils
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.messaging.FirebaseMessaging
import de.hdodenhof.circleimageview.CircleImageView
import java.time.LocalDate
import java.time.ZoneOffset


class VehicleFragment : Fragment() {
    private lateinit var vehicleTypesList: List<Triple<LinearLayout, CircleImageView, VehicleType>>
    private val Int.dp: Int
        get() {
            return (this * requireContext().resources.displayMetrics.density).toInt()
        }
    private lateinit var binding: FragmentVehicleBinding

    private val viewModel: AuthViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        // Inflate the layout for this fragment
        binding = FragmentVehicleBinding.inflate(inflater, container, false)

        vehicleTypesList = listOf(
            Triple(binding.sedanLayout, binding.sedanImage, VehicleType.SEDAN),
            Triple(binding.hatchbackLayout, binding.hatchbackImage, VehicleType.HATCHBACK),
            Triple(binding.suvLayout, binding.suvImage, VehicleType.SUV)
        )

//        viewModel.vehicleType.observe(viewLifecycleOwner) { vehicleType ->
//            when (vehicleType) {
//                VehicleType.SEDAN -> {
//                    vehicleTypesList.forEach { (_, imageview, _) ->
//                        imageview.borderWidth = 0.dp
//                        imageview.borderColor = requireContext().getColor(R.color.black)
//                    }
//
//                    binding.sedanImage.borderWidth = 2.dp
//                    binding.sedanImage.borderColor = requireContext().getColor(R.color.red)
//                }
//
//                VehicleType.HATCHBACK -> {
//                    vehicleTypesList.forEach { (_, imageview, _) ->
//                        imageview.borderWidth = 0.dp
//                        imageview.borderColor = requireContext().getColor(R.color.black)
//                    }
//
//                    binding.hatchbackImage.borderWidth = 2.dp
//                    binding.hatchbackImage.borderColor = requireContext().getColor(R.color.red)
//                }
//                VehicleType.SUV -> {
//                    vehicleTypesList.forEach { (_, imageview, _) ->
//                        imageview.borderWidth = 0.dp
//                        imageview.borderColor = requireContext().getColor(R.color.black)
//                    }
//
//                    binding.suvImage.borderWidth = 2.dp
//                    binding.suvImage.borderColor = requireContext().getColor(R.color.red)
//                }
//                null -> {
//                    vehicleTypesList.forEach { (_, imageview, _) ->
//                        imageview.borderWidth = 0.dp
//                        imageview.borderColor = requireContext().getColor(R.color.black)
//                    }
//                }
//            }
//        }

        vehicleTypesList.forEach { (selectedLayout, selectedImageview, selectedVehicleType) ->
            selectedLayout.setOnClickListener {
                vehicleTypesList.forEach { (layout, imageview, vehicleType) ->
                    imageview.borderWidth = 0.dp
                }

                selectedImageview.borderWidth = 2.dp
                selectedImageview.borderColor = requireContext().getColor(R.color.red)

                selectedImageview.animate()
                    .scaleX(1.1f)
                    .scaleY(1.1f)
                    .setDuration(150)
                    .withEndAction {
                        selectedImageview.animate().scaleX(1f).scaleY(1f).start()
                    }
                    .start()

                viewModel.setVehicleType(selectedVehicleType)

                binding.vehicleModel.requestFocus()
            }
        }

        binding.completeRegister.setOnClickListener {
            verifyRegisterAndComplete()
            return@setOnClickListener
        }

        return binding.root
    }

    private fun verifyRegisterAndComplete() {
        if (viewModel.getVehicleType() == null) {
            Snackbar.make(binding.root, "Select A Vehicle Type", Snackbar.LENGTH_SHORT).show()
            return
        }
        if (binding.vehicleModel.text!!.isEmpty()){
            Snackbar.make(binding.root, "Select A Vehicle Model", Snackbar.LENGTH_SHORT).show()
            binding.vehicleModel.requestFocus()
            return
        }

        if (binding.vehicleNumber.text!!.isEmpty()){
            Snackbar.make(binding.root, "Select A Vehicle Number", Snackbar.LENGTH_SHORT).show()
            binding.vehicleNumber.requestFocus()
            return
        }

        binding.loadingScreenLayout.loadingScreen.visibility = View.VISIBLE

        val vehicleModel = binding.vehicleModel.text.toString()
        val vehicleNumber = binding.vehicleNumber.text.toString()

        val vehicleInfo = VehicleInfo(
            viewModel.getVehicleType()!!,
            vehicleModel,
            vehicleNumber
        )

        viewModel.driver?.vehicle = vehicleInfo
        viewModel.driver?.doj = LocalDate.now(ZoneOffset.UTC)
            .atStartOfDay()
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()

        viewModel.updateUserInfo { completed ->
            if(completed){
                FirebaseMessaging.getInstance().token
                    .addOnSuccessListener { token ->
                        UserUtils.updateUserToken(token)
                    }
                    .addOnFailureListener { exception ->
                        exception.printStackTrace()
                    }
                startActivity(Intent(requireContext(), DriverHomeActivity::class.java))
                requireActivity().finish()
            }
            else{
                Snackbar.make(binding.root, "Cannot update driver info, please try again!", Snackbar.LENGTH_SHORT).show()
                binding.loadingScreenLayout.loadingScreen.visibility = View.GONE
            }
        }
    }

}