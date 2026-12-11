package com.example.zcar.ui.home

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import androidx.fragment.app.activityViewModels
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.example.zcar.R
import com.example.zcar.databinding.FragmentProfileBinding
import com.example.zcar.databinding.UploadDialogBinding
import com.example.zcar.models.DriverInfo
import com.example.zcar.models.VehicleInfo
import com.example.zcar.models.VehicleType
import com.example.zcar.utils.Constants
import com.example.zcar.utils.UrlUtils
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.i18n.phonenumbers.PhoneNumberUtil
import de.hdodenhof.circleimageview.CircleImageView
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale

class ProfileFragment : Fragment() {
    private lateinit var binding: FragmentProfileBinding

    private val viewModel: HomeViewModel by activityViewModels()

    val Int.dp: Int
        get() {
            return (requireContext().resources.displayMetrics.density * this).toInt()
        }

    private var selectedDateInMillis: Long? = null
    private lateinit var imageLauncher: ActivityResultLauncher<String>
    private lateinit var cameraLauncher: ActivityResultLauncher<Uri>
    private val auth = FirebaseAuth.getInstance()
    private val phoneNumberUtil = PhoneNumberUtil.getInstance()


    private lateinit var vehicleTypesList: List<Triple<LinearLayout, CircleImageView, VehicleType>>


    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentProfileBinding.inflate(inflater, container, false)


        binding.dob.setOnClickListener {
            showDatePicker()
        }
        val genderOptions = listOf("Male", "Female", "Prefer Not To Say")
        val adapter = ArrayAdapter(
            requireContext(),
//            android.R.layout.simple_dropdown_item_1line,
            R.layout.gender_popup_item_dark,
            R.id.genderTextview,
            genderOptions
        )
        binding.selectGender.setAdapter(adapter)

        val uploadDialogBinding = UploadDialogBinding.inflate(inflater)

        val uploadDialog = AlertDialog.Builder(requireContext())
            .setView(uploadDialogBinding.root)
            .setCancelable(false)
            .create()

        cameraLauncher =
            registerForActivityResult(ActivityResultContracts.TakePicture()) { result ->
                if (result) {
                    viewModel.profileUri?.let {
                        uploadDialogBinding.imagePreview.setImageURI(it)
                        uploadDialog.show()
                        uploadDialog.window?.setBackgroundDrawable(requireContext().getDrawable(R.drawable.progress_dialog_bg))
//                        viewModel.uploadUri(
//                            it,
//                            onProgress = { progress ->
//                                uploadDialogBinding.uploadProgressbar.progress = progress
//                                val progressData = "${progress}%"
//                                Log.d(this.javaClass.simpleName, "uploadImage: $progressData")
//                                uploadDialogBinding.progressText.text = progressData
//                            },
//                            onSuccess = { url ->
//                                urlImageHandler(url, binding.profile)
//                                uploadDialog.dismiss()
//                            })
                        viewModel.uploadUriCallback(
                            context = requireContext(),
                            uri = it,
                            onProgress = { progress ->
                                uploadDialogBinding.uploadProgressbar.progress = progress
                                val progressData = "${progress}%"
                                uploadDialogBinding.progressText.text = progressData
                            },
                            onSuccess = { url ->
                                urlImageHandler(url, binding.profile)
                                uploadDialog.dismiss()
                            }
                        )
                    }
                }
            }
        imageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                viewModel.profileUri = uri


                uploadDialogBinding.imagePreview.setImageURI(uri)
                uploadDialog.show()
                uploadDialog.window?.setBackgroundDrawable(requireContext().getDrawable(R.drawable.progress_dialog_bg))
//                viewModel.uploadUri(
//                    uri,
//                    onProgress = { progress ->
//                        uploadDialogBinding.uploadProgressbar.progress = progress
//                        val progressData = "${progress}%"
//                        Log.d(this.javaClass.simpleName, "uploadImage: $progressData")
//                        uploadDialogBinding.progressText.text = progressData
//                    },
//                    onSuccess = { url ->
//                        Log.d(this.javaClass.simpleName, "onCreateView:\n" +
//                                "$url")
//                        urlImageHandler(url, binding.profile)
//
//                        uploadDialog.dismiss()
//                    })
                viewModel.uploadUriCallback(
                    context = requireContext(),
                    uri = uri,
                    onProgress = { progress ->
                        uploadDialogBinding.uploadProgressbar.progress = progress
                        val progressData = "${progress}%"
                        uploadDialogBinding.progressText.text = progressData
                    },
                    onSuccess = { url ->
                        urlImageHandler(url, binding.profile)
                        uploadDialog.dismiss()
                    }
                )
            }
        }

        binding.openCamera.setOnClickListener {
            createEmptyFile()
            viewModel.profileUri?.let { input -> cameraLauncher.launch(input) }
        }

        binding.openGallery.setOnClickListener {
            imageLauncher.launch("image/*")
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
            if (actionId == EditorInfo.IME_ACTION_NEXT) {
                showDatePicker() {
                    binding.selectGender.showDropDown()
                }
                true
            } else {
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
//        binding.phoneNumber.setOnEditorActionListener { view, actionId, event ->
//            if (actionId == EditorInfo.IME_ACTION_NEXT) {
//
//                true
//            } else {
//                false
//            }
//        }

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
        if (auth.currentUser?.phoneNumber != null) {
//            val formattedPhoneNumber = phoneNumberUtil.format()
            binding.ccp.fullNumber = auth.currentUser!!.phoneNumber.toString()
            viewModel.setphoneLabelFloatState(true)
            viewModel.enablePhoneField = false
//            binding.phoneNumber.setText(auth.currentUser?.phoneNumber.toString())
        }
        if (!viewModel.enablePhoneField) {
            binding.phoneNumber.isEnabled = false
            binding.ccp.setCcpClickable(false)
        }
        viewModel.phoneLabelFloatState.observe(viewLifecycleOwner) { floatingLabel ->
            if (floatingLabel) {
                floatLabel(binding.phoneNumberLabel)
            } else {
                unfloatLabel(binding.phoneNumberLabel)
            }
        }

        binding.updateProfile.setOnClickListener {
            verifyRegisterForm()
            return@setOnClickListener
        }


        vehicleTypesList = listOf(
            Triple(binding.sedanLayout, binding.sedanImage, VehicleType.SEDAN),
            Triple(binding.hatchbackLayout, binding.hatchbackImage, VehicleType.HATCHBACK),
            Triple(binding.suvLayout, binding.suvImage, VehicleType.SUV)
        )

        vehicleTypesList.forEach { (selectedLayout, selectedImageview, selectedVehicleType) ->
            selectedLayout.setOnClickListener {
                selectVehicleType(selectedVehicleType)
                binding.vehicleModel.requestFocus()
            }
        }

        binding.vehicleModel.setOnEditorActionListener { view, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_NEXT) {
                binding.vehicleNumber.requestFocus()
                true
            } else {
                false
            }
        }
        binding.vehicleNumber.setOnEditorActionListener { view, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                verifyRegisterForm()
                true
            } else {
                false
            }
        }

        // loadData for the first time
        binding.loadingScreen.visibility = View.VISIBLE
        viewModel.getDriverInfo()
//        {driverInfo ->
//            binding.loadingScreen.isEnabled = false
//            bindDataToForm(driverInfo)
//        }
        viewModel.driver.observe(viewLifecycleOwner) { driverInfo ->
            driverInfo?.let {
                bindDataToForm(driverInfo)
                binding.loadingScreen.visibility = View.GONE
            }
        }


        return binding.root
    }

    private fun selectVehicleType(
        selectedVehicleType: VehicleType
    ) {
        vehicleTypesList.forEach { (layout, imageview, vehicleType) ->
            imageview.borderWidth = 0.dp
        }

        val selectedItem = vehicleTypesList.find { it.third == selectedVehicleType } ?: return
        val selectedImageView = selectedItem.second

        selectedImageView.borderWidth = 2.dp
        selectedImageView.borderColor = requireContext().getColor(R.color.red)

        selectedImageView.animate()
            .scaleX(1.1f)
            .scaleY(1.1f)
            .setDuration(150)
            .withEndAction {
                selectedImageView.animate().scaleX(1f).scaleY(1f).start()
            }
            .start()

        viewModel.setVehicleType(selectedVehicleType)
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

        if (viewModel.getVehicleType() == null) {
            Snackbar.make(binding.root, "Select A Vehicle Type", Snackbar.LENGTH_SHORT).show()
            return
        }
        if (binding.vehicleModel.text!!.isEmpty()) {
            Snackbar.make(binding.root, "Select A Vehicle Model", Snackbar.LENGTH_SHORT).show()
            binding.vehicleModel.requestFocus()
            return
        }

        if (binding.vehicleNumber.text!!.isEmpty()) {
            Snackbar.make(binding.root, "Select A Vehicle Number", Snackbar.LENGTH_SHORT).show()
            binding.vehicleNumber.requestFocus()
            return
        }
        binding.loadingScreen.visibility = View.VISIBLE

        val firstName = binding.firstName.text!!.toString()
        val lastName = binding.lastName.text!!.toString()
        val phoneNumber = binding.ccp.fullNumberWithPlus
        val gender = binding.selectGender.text!!.toString()
        val dob = selectedDateInMillis!!

        viewModel.driver.value?.let {


            val driver = DriverInfo(
                firstName,
                lastName,
                gender,
                dob,
                it.doj,
                phoneNumber,
                it.rating,
                it.trips,
                it.profileUrl,
                null
            )

            val vehicleModel = binding.vehicleModel.text.toString()
            val vehicleNumber = binding.vehicleNumber.text.toString()

            val vehicleInfo = VehicleInfo(
                viewModel.getVehicleType()!!,
                vehicleModel,
                vehicleNumber
            )

            driver.vehicle = vehicleInfo

            viewModel.driver.value = driver

            viewModel.updateUserInfo(requireContext()) { completed ->
                if (!completed) {
                    Snackbar.make(
                        binding.root,
                        "Cannot update driver info, please try again!",
                        Snackbar.LENGTH_SHORT
                    ).show()
                }

                binding.loadingScreen.visibility = View.GONE
            }
        }
    }

    private fun showDatePicker(afterDateSelected: () -> Unit = {}) {

        val dateContraints = CalendarConstraints.Builder()
            .setValidator(DateValidatorPointBackward.now())
            .build()

        val datePicker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Select Date")
            .setTheme(R.style.LightDatePickerTheme)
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

    private fun urlImageHandler(url: String, imageView: ImageView) {
        val profileFile = UrlUtils.getProfileCacheFile(url, requireContext())
        if (profileFile.exists()) {
            Log.d(this.javaClass.simpleName, "urlImageHandler: Using cached profile")
            imageView.setImageURI(Uri.fromFile(profileFile))
            return
        }

        viewModel.downloadUrl(
            url = url,
            file = profileFile,
            onComplete = {
                Log.d("in fragment", "urlImageHandler: loading file")
                imageView.setImageURI(Uri.fromFile(profileFile))
            }
        )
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

    private fun bindDataToForm(driverInfo: DriverInfo) {
        driverInfo.profileUrl?.let { profileUrl ->
            urlImageHandler(profileUrl, binding.profile)
        }

        binding.firstName.setText(driverInfo.firstName)
        binding.lastName.setText(driverInfo.lastName)
        binding.selectGender.setText(driverInfo.gender, false)

        val selectedDate = Date(driverInfo.dob)
        val format = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        val formattedDate = format.format(selectedDate)
        binding.dob.setText(formattedDate)
        selectedDateInMillis = driverInfo.dob

        binding.ccp.fullNumber = driverInfo.phoneNumber
        viewModel.setphoneLabelFloatState(true)

        driverInfo.vehicle?.let {
            selectVehicleType(it.vehicleType)
            binding.vehicleModel.setText(it.vehicleModel)
            binding.vehicleNumber.setText(it.vehicleNumber)
        }

    }

}