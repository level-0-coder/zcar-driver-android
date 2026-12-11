package com.example.zcar.ui.home

import android.app.NotificationManager
import android.content.Context
import android.graphics.BitmapFactory
import android.location.Location
import android.net.Uri
import android.os.CountDownTimer
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zcar.R
import com.example.zcar.dto.AutoCompleteItem
import com.example.zcar.dto.RouteResult
import com.example.zcar.models.DriverInfo
import com.example.zcar.models.ResponseState
import com.example.zcar.models.VehicleType
import com.example.zcar.repository.LocationRepository
import com.example.zcar.repository.UserRepository
import com.example.zcar.utils.Constants
import com.example.zcar.utils.LocationSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.maplibre.android.geometry.LatLng
import java.io.File
import kotlin.random.Random
import kotlin.random.nextInt

class HomeViewModel() : ViewModel() {


    var driver: MutableLiveData<DriverInfo?> = MutableLiveData(null)
    var profileUri: Uri? = null
    private val locationRepository = LocationRepository.getInstance()
    private val userRepository = UserRepository.getInstance()

    var vehicleType: MutableLiveData<VehicleType?> = MutableLiveData<VehicleType?>(null)
    var phoneLabelFloatState: MutableLiveData<Boolean> = MutableLiveData(false)
    var enablePhoneField: Boolean = true

    var currentLocation: Location? = null

    var lastNRawGpsPoints = ArrayDeque<Location>()

    val customerRouteResult: MutableLiveData<RouteResult?> = MutableLiveData(null)
    val currentToPickupRouteResult: MutableLiveData<RouteResult?> = MutableLiveData(null)

    var pickupLocation: AutoCompleteItem? = null
    var destinationLocation: AutoCompleteItem? = null
//    var phoneNumber: String? = null

    var firstTimeZoom: Boolean = true

    var reachedPickup: Boolean = false
    var reachedDrop: Boolean = false

    fun setVehicleType(type: VehicleType) {
        vehicleType.value = type
    }

    fun getVehicleType(): VehicleType? {
        return vehicleType.value
    }

    fun setphoneLabelFloatState(floatingLabel: Boolean) {
        phoneLabelFloatState.value = floatingLabel
    }


    fun updateUserInfo(context: Context, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            if (driver.value == null) {
                Log.d(
                    this@HomeViewModel.javaClass.simpleName, "updateUserInfo: No Driver Info Found!"
                )
                return@launch
            } else {
                userRepository.updateDriverInfo(context, driver.value!!, profileUri).onSuccess {
                    onComplete(true)
                }.onFailure { exception ->
                    exception.printStackTrace()
                    onComplete(false)
                }
            }
        }
    }


    fun uploadUri(
        context: Context, uri: Uri, onProgress: (Int) -> Unit, onSuccess: (String) -> Unit
    ) {
        viewModelScope.launch {
            userRepository.updateProfile(context, uri) { progress ->
                onProgress(progress)
            }.onSuccess { newProfileUrl ->
                val driver = driver.value
                driver?.let {
                    it.profileUrl = newProfileUrl
                    this@HomeViewModel.driver.value = it
                }
                onSuccess(newProfileUrl)
            }.onFailure { exception ->
                Log.d(this.javaClass.simpleName, "uploadUri: ${exception.toString()}")
            }
        }
    }

    fun uploadUriCallback(
        context: Context, uri: Uri, onProgress: (Int) -> Unit, onSuccess: (String) -> Unit
    ) {
        viewModelScope.launch {
            userRepository.updateProfileCallback(
                context = context,
                uri = uri,
                progressCallback = { progress ->
                    onProgress(progress)
                },
                successCallback = { url ->
                    val driver = driver.value
                    driver?.let {
                        it.profileUrl = url
                        this@HomeViewModel.driver.value = it
                    }
                    onSuccess(url)
                })
        }
    }

    fun driverOnline(lat: Double, lon: Double) {
        viewModelScope.launch {
            locationRepository.startOnlineListener(lat, lon)
        }
    }

    fun driverOffline() {
        viewModelScope.launch {
            currentLocation = null
            lastNRawGpsPoints.clear()
            locationRepository.stopOnlineListener()
        }
    }

    fun updateLocation(newLocation: Location, context: Context): Boolean {
        if (currentLocation == null) {
            currentLocation = newLocation
        }
//        else if (currentLocation!!.distanceTo(newLocation) < Constants.MIN_LOCATION_DIFF) {
//            return false
//        }


        viewModelScope.launch {
            if (lastNRawGpsPoints.size >= 10) {
                lastNRawGpsPoints.removeFirst()
            }
            lastNRawGpsPoints.addLast(newLocation)

            val roadMappedLocation =
                locationRepository.getRoadMappedLocation(lastNRawGpsPoints) ?: newLocation
            currentLocation = roadMappedLocation

            locationRepository.sourceBasedUpdateLocation(
                roadMappedLocation.latitude, roadMappedLocation.longitude
            )

            // check if following a ride
            val currentLatLng = LatLng(currentLocation!!.latitude, currentLocation!!.longitude)
            val pickupLocationInstance = pickupLocation
            val dropLocationInstance = destinationLocation
            if (onRide) {
                // check if pickup reached


                if (pickupLocationInstance != null) {
                    // check if pickup is reached
                    if (!reachedPickup && currentLatLng.distanceTo(
                            LatLng(
                                pickupLocationInstance.lat,
                                pickupLocationInstance.lon
                            )
                        ) < Constants.PICK_MIN_DIST
                    ) {
                        reachedPickup = true

                        currentToPickupRouteResult.value = null
                        customerRouteResult.value = null

                        // show notification
                        val notification = NotificationCompat.Builder(
                            context,
                            Constants.DRIVER_NOTIFICATION_CHANNEL_ID
                        )
                            .setContentTitle("You have arrived at ${pickupLocationInstance.display_place}")
                            .setSmallIcon(R.drawable.cart)
                            .setLargeIcon(
                                BitmapFactory.decodeResource(
                                    context.resources,
                                    R.drawable.car
                                )
                            )
                            .build()

                        val notificationManager =
                            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

                        notificationManager.notify(Random.nextInt(), notification)

                    }
                }
                if (dropLocationInstance != null) {
                    // check if drop is reached
                    if (reachedPickup && !reachedDrop && currentLatLng.distanceTo(
                            LatLng(
                                dropLocationInstance.lat,
                                dropLocationInstance.lon
                            )
                        ) < Constants.PICK_MIN_DIST
                    ) {
                        reachedDrop = true

                        customerRouteResult.value = null
                        currentToPickupRouteResult.value = null

                        // show notification
                        val notification = NotificationCompat.Builder(
                            context,
                            Constants.DRIVER_NOTIFICATION_CHANNEL_ID
                        )
                            .setContentTitle("You have arrived at ${dropLocationInstance.display_place}")
                            .setSmallIcon(R.drawable.cart)
                            .setLargeIcon(
                                BitmapFactory.decodeResource(
                                    context.resources,
                                    R.drawable.car
                                )
                            )
                            .build()

                        val notificationManager =
                            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

                        notificationManager.notify(Random.nextInt(), notification)

                        // set variables back to normal mode
                        onRide = false
                        reachedDrop = false
                        reachedPickup = false
                        pickupLocation = null
                        destinationLocation = null
                        rideInfoPanelState.value = false


                        // set the driver back to city mode
                        locationRepository.removeTripLocation()
                        locationRepository.locationSource = LocationSource.CITY
                        locationRepository.stopRootOnlineListener()
                        locationRepository.startOnlineListener(
                            currentLatLng.latitude,
                            currentLatLng.longitude
                        )
                    }
                }

            }
            if (onRide) {
                // update route
                val pickup = pickupLocation ?: return@launch
                val drop = destinationLocation ?: return@launch

                if (!reachedPickup) {
                    locationRepository.getRoute(
                        LatLng(currentLocation!!.latitude, currentLocation!!.longitude),
                        LatLng(pickup.lat, pickup.lon)
                    ).onSuccess { routeResult ->
                        currentToPickupRouteResult.value = routeResult
                    }.onFailure { exception ->
                        exception.printStackTrace()
                        return@onFailure
                    }
                } else {
                    locationRepository.getRoute(
                        LatLng(currentLocation!!.latitude, currentLocation!!.longitude),
                        LatLng(drop.lat, drop.lon)
                    ).onSuccess { routeResult ->
                        customerRouteResult.value = routeResult
                    }.onFailure { exception ->
                        exception.printStackTrace()
                        return@onFailure
                    }
                }
            }
        }
        return true
    }

    fun getDriverInfo(onComplete: (driverInfo: DriverInfo) -> Unit = {}) {
        viewModelScope.launch {
            userRepository.fetchDriverInfo().onSuccess { driverInfo ->
                driver.value = driverInfo

                onComplete(driverInfo)
            }.onFailure { exception ->
                exception.printStackTrace()
            }
        }
    }

    fun downloadUrl(url: String, file: File, onComplete: () -> Unit) {
        viewModelScope.launch {
            userRepository.downloadFromUrl(
                url = url, file = file, onComplete = {
                    onComplete()
                })
        }
    }

    suspend fun logout(): Result<Unit> {
        return userRepository.logout()
    }

    var riderUid: String? = null
    val buttonLayoutState: MutableLiveData<Boolean> = MutableLiveData(false)
    fun startListeningToMessages(context: Context) {
        viewModelScope.launch {
            userRepository.messageFlow.collect { riderRequest ->

                if(onRide){
                    userRepository.sendResponse(
                        riderRequest.fromUid,
                        ResponseState.REJECTED,
                        null
                    )
                    return@collect
                }

                // show notification
                val notification =
                    NotificationCompat.Builder(context, Constants.DRIVER_NOTIFICATION_CHANNEL_ID)
                        .setContentTitle("New Ride Request Arrived")
                        .setSmallIcon(R.drawable.cart)
                        .setLargeIcon(
                            BitmapFactory.decodeResource(
                                context.resources,
                                R.drawable.car
                            )
                        )
                        .build()

                val notificationManager =
                    context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

                notificationManager.notify(Random.nextInt(), notification)

                pickupLocation = riderRequest.startLocation
                destinationLocation = riderRequest.endLocation

                locationRepository.getRoute(
                    LatLng(riderRequest.startLocation.lat, riderRequest.startLocation.lon),
                    LatLng(riderRequest.endLocation.lat, riderRequest.endLocation.lon)
                ).onSuccess { routeResult ->
                    customerRouteResult.value = routeResult
                }.onFailure { exception ->
                    exception.printStackTrace()
                    return@onFailure
                }

                val currentLocationInstance = currentLocation
                if (currentLocationInstance == null) {
                    Log.d(
                        "messageResponse",
                        "startListeningToMessages: Current Location is not available"
                    )
                }
                locationRepository.getRoute(
                    LatLng(currentLocationInstance!!.latitude, currentLocationInstance.longitude),
                    LatLng(riderRequest.startLocation.lat, riderRequest.startLocation.lon)
                ).onSuccess { routeResult ->
                    currentToPickupRouteResult.value = routeResult
                }.onFailure { exception ->
                    exception.printStackTrace()
//                    return@onFailure
                }


                riderUid = riderRequest.fromUid
                buttonLayoutState.value = true
            }
        }
    }

    fun clearCurrentRide() {
        pickupLocation = null
        destinationLocation = null
        customerRouteResult.value = null
        currentToPickupRouteResult.value = null
        riderUid = null
        rideInfoPanelState.value = false
    }

    fun sendReject() {
        rideInfoPanelState.value = false
        buttonLayoutState.value = false
        val riderid = riderUid
        clearCurrentRide()
        if (riderid == null) {
            Log.d("reject", "sendReject: no request to process")
            return
        }
        viewModelScope.launch {

            userRepository.sendResponse(
                riderid,
                ResponseState.REJECTED,
                null
            )
        }
    }

    var onRide: Boolean = false
    fun sendAccept() {
        onRide = true
        buttonLayoutState.value = false

        val riderid = riderUid
        if (riderid == null) {
            Log.d("reject", "sendReject: no request to process")
            return
        }
        viewModelScope.launch {

            userRepository.sendResponse(
                riderid,
                ResponseState.ACCEPTED,
                driver.value
            )

            locationRepository.removeCityLocation()
            locationRepository.locationSource = LocationSource.ROOT
            locationRepository.stopOnlineListener()
            locationRepository.startRootOnlineListener()
        }
    }

    val rideInfoPanelState: MutableLiveData<Boolean> = MutableLiveData(false)
}