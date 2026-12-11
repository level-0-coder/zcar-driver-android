package com.example.zcar.ui.auth

import android.animation.ValueAnimator
import android.app.DatePickerDialog
import android.content.Intent
import android.icu.util.Calendar
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.registerForActivityResult
import androidx.core.content.FileProvider
import androidx.fragment.app.activityViewModels
import androidx.navigation.NavController
import androidx.navigation.fragment.findNavController
import com.example.zcar.R
import com.example.zcar.databinding.FragmentRegisterBinding
import com.example.zcar.databinding.ImagePickerBottomsheetBinding
import com.example.zcar.models.DriverInfo
import com.example.zcar.repository.UserRepository
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.card.MaterialCardView
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.i18n.phonenumbers.PhoneNumberUtil
import io.github.jan.supabase.auth.auth
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.properties.Delegates


class RegisterFragment : Fragment() {
    private lateinit var navController: NavController
    val Int.dp: Int
        get() {
            return (requireContext().resources.displayMetrics.density * this).toInt()
        }

    private var selectedDateInMillis: Long? = null
    private lateinit var imageLauncher: ActivityResultLauncher<String>
    private lateinit var cameraLauncher: ActivityResultLauncher<Uri>
    private lateinit var binding: FragmentRegisterBinding
    private val auth = FirebaseAuth.getInstance()
    private val phoneNumberUtil = PhoneNumberUtil.getInstance()

    private val viewModel: AuthViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        // Inflate the layout for this fragment
        binding = FragmentRegisterBinding.inflate(inflater, container, false)

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

//        binding.dobLayout.setEndIconOnClickListener {
//            showDatePicker()
//        }
        binding.dob.setOnClickListener {
            showDatePicker()
        }
        val genderOptions = listOf("Male", "Female", "Prefer Not To Say")
        val adapter = ArrayAdapter(
            requireContext(),
//            android.R.layout.simple_dropdown_item_1line,
            R.layout.gender_popup_item,
            R.id.genderTextview,
            genderOptions
        )
        binding.selectGender.setAdapter(adapter)

        binding.profileLayout.setOnClickListener {
            showImagePickerBottomsheet()
        }

        cameraLauncher =
            registerForActivityResult(ActivityResultContracts.TakePicture()) { result ->
                if (result) {
                    binding.profile.setImageURI(viewModel.profileUri)
                }
            }
        imageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                viewModel.profileUri = uri
                binding.profile.setImageURI(uri)
            }
        }

        binding.phoneNumber.onFocusChangeListener = View.OnFocusChangeListener { view, hasFocus ->
            if (hasFocus) {
                binding.phoneNumberField.isSelected = true
                if (binding.phoneNumber.text.isEmpty()) {
                    viewModel.setphoneLabelFloatState(true)
                }
            } else {
                binding.phoneNumberField.isSelected = false
                if (binding.phoneNumber.text.isEmpty()) {
                    viewModel.setphoneLabelFloatState(false)
                }
            }
        }
        binding.firstName.setOnEditorActionListener { view, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_NEXT) {
                binding.lastName.requestFocus()
                true
            } else {
                false
            }
        }
        binding.lastName.setOnEditorActionListener { view, actionId, event ->
            if(actionId == EditorInfo.IME_ACTION_NEXT){
                showDatePicker(){
                    binding.selectGender.showDropDown()
                }
                true
            }
            else{
                false
            }
        }
//        binding.dob.setOnEditorActionListener { view, actionId, event ->
//            if(actionId == EditorInfo.IME_ACTION_NEXT){
//                binding.selectGender.requestFocus()
//                true
//            }
//            else{
//                false
//            }
//        }
        binding.phoneNumber.setOnEditorActionListener { view, actionId, event ->
            if(actionId == EditorInfo.IME_ACTION_DONE){
                verifyRegisterForm()
                true
            }
            else{
                false
            }
        }

        binding.ccp.registerCarrierNumberEditText(binding.phoneNumber)
//        binding.phoneNumber.addTextChangedListener(object : TextWatcher {
//            override fun afterTextChanged(text: Editable) {
//                if (text.isEmpty()) {
//                    unfloatLabel(binding.phoneNumberLabel)
//                } else {
//                    floatLabel(binding.phoneNumberLabel)
//                }
//            }
//
//            override fun beforeTextChanged(p0: CharSequence?, p1: Int, p2: Int, p3: Int) {}
//
//            override fun onTextChanged(p0: CharSequence?, p1: Int, p2: Int, p3: Int) {}
//        })
//        if (auth.currentUser?.phoneNumber != null) {
////            val formattedPhoneNumber = phoneNumberUtil.format()
//            binding.ccp.fullNumber = auth.currentUser!!.phoneNumber.toString()
//            viewModel.setphoneLabelFloatState(true)
//            viewModel.enablePhoneField = false
////            binding.phoneNumber.setText(auth.currentUser?.phoneNumber.toString())
//        }


        val user = UserRepository.getSupabaseClientInstance().auth.currentUserOrNull()

        if (user?.phone?.isNotEmpty() == true) {
            Log.d(this.javaClass.simpleName, "onViewCreated: ${user.phone}")
            binding.ccp.fullNumber = user.phone!!
            viewModel.setphoneLabelFloatState(true)
            viewModel.enablePhoneField = false
        }

        if(!viewModel.enablePhoneField){
            binding.phoneNumber.isEnabled = false
            binding.ccp.setCcpClickable(false)
        }
        viewModel.phoneLabelFloatState.observe(viewLifecycleOwner){ floatingLabel ->
            if(floatingLabel){
                floatLabel(binding.phoneNumberLabel)
            }
            else{
                unfloatLabel(binding.phoneNumberLabel)
            }
        }

        binding.nextRegister.setOnClickListener {
            verifyRegisterForm()
            return@setOnClickListener
        }

        navController = findNavController()
    }

    private fun verifyRegisterForm() {
        if (binding.firstName.text!!.isEmpty()) {
            Snackbar.make(binding.root, "Enter First Name", Snackbar.LENGTH_SHORT).show()
            binding.firstName.requestFocus()
            return
        }
        if (binding.lastName.text!!.isEmpty()) {
            Snackbar.make(binding.root, "Enter Last Name", Snackbar.LENGTH_SHORT).show()
            binding.lastName.requestFocus()
            return
        }
        if (selectedDateInMillis == null) {
            Snackbar.make(binding.root, "Select Date Of Birth", Snackbar.LENGTH_SHORT).show()
            return
        }
        if (binding.selectGender.text.isEmpty()) {
            Snackbar.make(binding.root, "Select Gender", Snackbar.LENGTH_SHORT).show()
            binding.selectGender.showDropDown()
            return
        }
        if (binding.phoneNumber.text!!.isEmpty()) {
            Snackbar.make(binding.root, "Enter Phone Number", Snackbar.LENGTH_SHORT).show()
            binding.phoneNumber.requestFocus()
            return
        }

        val firstName = binding.firstName.text!!.toString()
        val lastName = binding.lastName.text!!.toString()
        val phoneNumber = binding.ccp.fullNumberWithPlus
        val gender = binding.selectGender.text!!.toString()
        val dob = selectedDateInMillis!!

        viewModel.driver = DriverInfo(
            firstName,
            lastName,
            gender,
            dob,
            0,
            phoneNumber,
            0.0f,
            0,
            null,
            null
        )

        navController.navigate(R.id.action_registerFragment_to_vehicleFragment)
    }

    private fun showDatePicker(afterDateSelected: ()->Unit = {}) {

        val dateContraints = CalendarConstraints.Builder()
            .setValidator(DateValidatorPointBackward.now())
            .build()

        val datePicker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Select Date")
            .setTheme(R.style.DarkDatePickerTheme)
            .setSelection(MaterialDatePicker.todayInUtcMilliseconds())
            .setCalendarConstraints(dateContraints)
            .build()
        datePicker.show(parentFragmentManager, "DATE_PICKER")

        datePicker.addOnPositiveButtonClickListener { selection ->
            selectedDateInMillis = selection
            val selectedDate = Date(selection)
            val format = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            val formattedDate = format.format(selectedDate)
            binding.dob.setText(formattedDate)

            afterDateSelected()
        }

//        val calendar = Calendar.getInstance()
//        val dialog = DatePickerDialog(
//            requireContext(),
//            { view, year, month, dayOfMonth ->
//                val dobDate = "$dayOfMonth/$month/$year"
//                binding.dob.setText(dobDate)
//            },
//            calendar.get(Calendar.YEAR),
//            calendar.get(Calendar.MONTH),
//            calendar.get(Calendar.DAY_OF_MONTH)
//        )
//        dialog.datePicker.maxDate = System.currentTimeMillis()
//        dialog.show()
    }

    private fun showImagePickerBottomsheet() {
        val bottomSheet = BottomSheetDialog(requireContext(), R.style.ImagePickerBottomSheetStyle)

        val bottomSheetBinding = ImagePickerBottomsheetBinding.inflate(layoutInflater)

        bottomSheet.setContentView(bottomSheetBinding.root)

        bottomSheetBinding.openCamera.setOnClickListener {
            bottomSheetBinding.openCamera.isSelected = true
            // launch camera
            createEmptyFile()
            viewModel.profileUri?.let { input -> cameraLauncher.launch(input) }
            bottomSheet.dismiss()
        }
        bottomSheetBinding.openGallery.setOnClickListener {
            bottomSheetBinding.openGallery.isSelected = true
            // launch image picker
            imageLauncher.launch("image/*")
            bottomSheet.dismiss()
        }

        bottomSheet.show()
    }

    private fun createEmptyFile() {
        val profileDir = File(requireContext().filesDir, "Profile")
        if (!profileDir.exists()) {
            profileDir.mkdirs()
        }
        val profileFile = File(profileDir, "profile_${System.currentTimeMillis()}.jpg")
        if (!profileFile.exists()) {
            profileFile.createNewFile()
        }
        val sharedUri = FileProvider.getUriForFile(
            requireContext(),
            "${requireContext().packageName}.fileprovider",
            profileFile
        )
        viewModel.profileUri = sharedUri
//        return sharedUri
    }

    private fun floatLabel(label: TextView) {
        label.post {
            val parent = label.parent as View
            val targetX = parent.x
            val curX = label.x
//            val translationX = targetX - curX
            val translationX = -label.left.toFloat()
            label.animate()
                .scaleX(0.75f)
                .scaleY(0.75f)
                .translationY(-parent.height.toFloat() / 2)
                .translationX(translationX)
                .setDuration(200)
                .start()
        }
    }

    private fun unfloatLabel(label: TextView) {
        label.post {
            label.animate()
                .scaleX(1f)
                .scaleY(1f)
                .translationX(0f)
                .translationY(0f)
                .setDuration(200)
                .start()
        }
    }

    private fun updatePhoneLabelState() {
        if (binding.phoneNumber.text?.isNotEmpty() == true) {
            floatLabel(binding.phoneNumberLabel)
        } else {
            unfloatLabel(binding.phoneNumberLabel)
        }
    }

}