package com.example.zcar.ui.auth

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.application
import androidx.lifecycle.viewModelScope
import com.example.zcar.models.DriverInfo
import com.example.zcar.models.VehicleType
import com.example.zcar.repository.UserRepository
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AuthViewModel(application: Application) : AndroidViewModel(application) {

    var phoneNumber: String? = null
    var countryCode: String? = null

    var driver: DriverInfo? = null
    var profileUri: Uri? = null

    var vehicleType: MutableLiveData<VehicleType?> = MutableLiveData<VehicleType?>(null)

    var phoneLabelFloatState: MutableLiveData<Boolean> = MutableLiveData(false)
    var enablePhoneField: Boolean = true

    private val userRepository = UserRepository.getInstance()

    var phoneNumberVerificationId: String? = null
    var resentOtpToken: PhoneAuthProvider.ForceResendingToken? = null
//    var remainingTimerTicks: MutableLiveData<Long> = MutableLiveData(0)

    fun setVehicleType(type: VehicleType) {
        vehicleType.value = type
    }

    fun getVehicleType(): VehicleType? {
        return vehicleType.value
    }

    fun setphoneLabelFloatState(floatingLabel: Boolean) {
        phoneLabelFloatState.value = floatingLabel
    }

    fun userInfoExists(onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                userRepository.checkCurrentDriverInfoExists()
            }
            onComplete(result)
        }
    }

    fun updateUserInfo(onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            if (driver == null) {
                Log.d(
                    this@AuthViewModel.javaClass.simpleName,
                    "updateUserInfo: No Driver Info Found!"
                )
                return@launch
            } else {
                userRepository.updateDriverInfo(application.applicationContext,driver!!, profileUri)
                    .onSuccess {
                        onComplete(true)
                    }
                    .onFailure { exception ->
                        exception.printStackTrace()
                        onComplete(false)
                    }
            }
        }
    }

//    fun uploadUri(uri: Uri, onSuccess: (String)->Unit){
//        viewModelScope.launch {
//            userRepository.updateProfile(uri)
//                .onSuccess { newProfileUrl ->
//                    onSuccess(newProfileUrl)
//                }
//                .onFailure { exception ->
//                    Log.d(this.javaClass.simpleName, "uploadUri: ${exception.toString()}")
//                }
//        }
//    }


//
//    fun otpTimerStart(seconds: Long){
//        viewModelScope.launch {
//            for(i in seconds downTo 0){
//                Log.d(this@AuthViewModel.javaClass.simpleName, "otpTimerStart: remaining ticks: $i")
//                remainingTimerTicks.value = i
//                delay(1000)
//            }
//        }
//    }


    suspend fun signInWithPhoneNumber(phoneNumber: String): Result<Unit> {
        return userRepository.signInWithPhoneNumber(phoneNumber)
    }

    suspend fun verifyOtp(otp: String): Result<Unit> {
        return userRepository.verifyPhoneNumberOtp(phoneNumber!!, otp)
    }

    suspend fun signInWithGoogle(idToken: String): Result<Unit> {
        return userRepository.signInWithGoogle(idToken)
    }
}