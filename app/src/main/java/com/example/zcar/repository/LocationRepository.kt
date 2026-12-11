package com.example.zcar.repository

import android.location.Location
import android.util.Log
import com.example.zcar.utils.AuthProvider
import com.example.zcar.utils.Constants
import com.example.zcar.dto.RetrofitInstance
import com.example.zcar.dto.RouteResult
import com.example.zcar.utils.LocationSource
import com.firebase.geofire.GeoFire
import com.firebase.geofire.GeoLocation
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.storage.Storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.maplibre.android.geometry.LatLng
import kotlin.math.log

class LocationRepository {
    private constructor()

    private var currentCityLatLng: LatLng? = null
    private var lastCalltime_cityCallback: Long = System.currentTimeMillis()
    private var lastCalltime: Long = System.currentTimeMillis()
    private val auth = FirebaseAuth.getInstance()
    private val db = Firebase.database
    private val connectedInfoRef = db.getReference(".info/connected")
    private val driverLocationRef = db.getReference(Constants.ONLINE_DRIVER_LOCATIONS_REF)
    private lateinit var currentDriverLocationRef: DatabaseReference

    private var currentCity: String? = null

    companion object {
        var supabaseClient: SupabaseClient? = null
        fun getSupabaseClientInstance(): SupabaseClient {
            if (supabaseClient == null) {
                val supabase = createSupabaseClient(
                    supabaseUrl = Constants.SUPABASE_URL,
                    supabaseKey = Constants.SUPABASE_KEY
                ) {
                    install(Auth)
                    install(Storage)
                }
                supabaseClient = supabase
                return supabase
            } else {
                return supabaseClient!!
            }
        }

        private var INSTANCE: LocationRepository? = null
        fun getInstance(): LocationRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LocationRepository().also {
                    INSTANCE = it
                }
            }
        }
    }

    fun getUIDSupabase(): String? {
        return getSupabaseClientInstance().auth.currentUserOrNull()?.id
    }

    fun getUIDFirebase(): String? {
        return auth.currentUser?.uid
    }

    fun getUID(): String? {
        if (Constants.AUTH_PROVIDER == AuthProvider.SUPABASE) {
            return getUIDSupabase()
        } else {
            return getUIDFirebase()
        }
    }


    private val connectionListener: ValueEventListener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
            val isConnected = snapshot.getValue(Boolean::class.java) ?: false
            if (isConnected) {
//                Log.d("LocationRepository", "listener: ${currentDriverLocationRef.path}")
                currentDriverLocationRef.onDisconnect().removeValue()
            }
        }

        override fun onCancelled(p0: DatabaseError) {}
    }

    suspend fun startRootOnlineListener(){
        val uid = getUID() ?: return
        currentDriverLocationRef = driverLocationRootRef.child(uid)
        connectedInfoRef.addValueEventListener(connectionListener)
    }

    fun stopRootOnlineListener(){
        connectedInfoRef.removeEventListener(connectionListener)
    }

    suspend fun startOnlineListener(lat: Double, lon: Double, city: String? = null) {
        // here the value event listener makes sure that for every connected session a onDisconnect() is connected
        // (it gets lost after the session gets disconnected) so it is called repeadtedly here
        // whenever connection status (connected or not connected) changes connectionListener is triggered
        // in connectionListener we check when database is connected then we attach the onDisconnect().removeValue()
        val uid = getUID() ?: return
        var cityParam: String? = city
        withContext(Dispatchers.IO) {
            if (cityParam == null) {
                cityParam = getCity(lat, lon) ?: return@withContext
            }
            if (currentCity != cityParam) {
                currentCityLatLng = LatLng(lat, lon)
                currentCity = cityParam
            }
            currentDriverLocationRef = driverLocationRef.child(cityParam).child(uid)
            connectedInfoRef.addValueEventListener(connectionListener)
        }
    }

    fun stopOnlineListener() {
        connectedInfoRef.removeEventListener(connectionListener)
    }

    suspend fun updateLocation(latitude: Double, longitude: Double) {
//        currentCityLatLng?.let {
//            if (it.distanceTo(
//                    LatLng(
//                        latitude,
//                        longitude
//                    )
//                ) < Constants.MIN_MOVEMENT_DISTANCE
//            ) {
//                Log.d("updateLocation", "updateLocation: using cache")
//                return
//            }
//        }

        val uid = getUID() ?: return
        Log.d("Firebase_update", "updateLocation: $latitude,$longitude")

        withContext(Dispatchers.IO) {
            val city = getCity(latitude, longitude) ?: return@withContext
            Log.d(
                "Firebase_update", "updateLocation:\n" +
                        "city: $currentCity"
            )
            if (currentCity != city) {
                stopOnlineListener()

                currentCity?.let {
                    driverLocationRef.child(it).child(uid).removeValue()
                        .addOnSuccessListener {
                            Log.d(
                                "Firebase_update",
                                "updateLocation: removed location at $currentCity"
                            )
                        }
                        .addOnFailureListener { exception ->
                            exception.printStackTrace()
                            Log.d(
                                "Firebase_update",
                                "updateLocation: remove location failed at $currentCity\n"
                            )

                        }
                }
                startOnlineListener(latitude, longitude, city)
            }
            val geoFire: GeoFire = GeoFire(driverLocationRef.child(city))

            Log.d(
                "Firebase_update", "city: ${currentCity}\n" +
                        "updateLocation: $latitude,$longitude"
            )
            geoFire.setLocation(
                uid, GeoLocation(latitude, longitude)
            ) { key, error ->
                if (error != null) {
                    error.toException().printStackTrace()
                }
            }

        }
    }

    suspend fun getCity(lat: Double, lon: Double): String? {
        try {
//            if (System.currentTimeMillis() - lastCalltime_cityCallback < 3000L) {
//                Log.d(
//                    "snapped_location", "getCity:\n" +
//                            "Debounced"
//                )
//                return null
//            }

            lastCalltime_cityCallback = System.currentTimeMillis()
            currentCityLatLng?.let {
                if (it.distanceTo(LatLng(lat, lon)) <= Constants.CITY_MIN_DIST) {
                    if (currentCity != null) {
                        Log.d(
                            "snapped_location", "getCity:\n" +
                                    "Using cache city value"
                        )
                        return currentCity
                    }
                }
            }
            val response = RetrofitInstance.locationIQApi.reverseGeocode(
                Constants.LOCATION_IQ_ACCESS_TOKEN,
                lat, lon
            )
            if (response.isSuccessful) {
                val result = response.body()
//                handle it when calling
//                val city = result?.address?.city
//                if (city != null) {
//                    currentCity = city
//                    currentCityLatLng = LatLng(lat, lon)
//                }
                return result?.address?.city.toString()
            } else {
                throw RuntimeException(
                    "Cannot fetch location info: Reverse Geocoding failed\n" +
                            "${response.errorBody()?.string()}"
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    suspend fun getRoadMappedLocation(lastNPoints: ArrayDeque<Location>): Location? {
        try {
            if (System.currentTimeMillis() - lastCalltime < 3000) {
                Log.d(
                    "snapped_location", "getRoadMappedLocation:\n" +
                            "Debounced"
                )
                return null
            }
            lastCalltime = System.currentTimeMillis()
            if (lastNPoints.size <= 1) {
                return null
            }
            val coordinates = lastNPoints.joinToString(";") {
                "${it.longitude},${it.latitude}"
            }
            val response = RetrofitInstance.locationIQApi.getMatchingRoadPoint(
                coordinates,
                Constants.LOCATION_IQ_ACCESS_TOKEN
            )
            if (response.isSuccessful) {
                val result = response.body()
                Log.d(
                    "snapped_location",
                    "getRoadMappedLocation: snapped result: ${response.body()}"
                )
                val snappedLocation = result?.tracepoints?.lastOrNull() ?: return null

                Log.d(
                    "snapped_location", "getRoadMappedLocation:\n" +
                            "lat:${snappedLocation.location[1]}\n" +
                            "lon:${snappedLocation.location[0]}"
                )

                return Location("matched").apply {
                    latitude = snappedLocation.location[1]
                    longitude = snappedLocation.location[0]
                }
            } else {
                throw RuntimeException(
                    "Cannot fetch snapped location: Matching Api failed\n" +
                            response.errorBody()?.string()
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }

    suspend fun getRoute(start: LatLng, end: LatLng): Result<RouteResult> {
        try {
            val coords =
                "" + start.longitude + "," + start.latitude + ";" + end.longitude + "," + end.latitude
            val response =
                RetrofitInstance.locationIQApi.getRoute(coords, Constants.LOCATION_IQ_ACCESS_TOKEN)
            if (response.isSuccessful) {
                val result = response.body()
                result?.let {
                    return Result.success(result)
                }
                throw RuntimeException("No Route data in the result")
            } else {
                throw RuntimeException(response.errorBody()?.string())
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    fun removeCityLocation() {
        val uid = getUID() ?: return
        currentCity?.let {
            driverLocationRef.child(it).child(uid).removeValue()
                .addOnSuccessListener {
                    Log.d(
                        "Firebase_update",
                        "updateLocation: removed location at $currentCity"
                    )
                    currentCity = null
                    currentCityLatLng = null
                }
                .addOnFailureListener { exception ->
                    exception.printStackTrace()
                    Log.d(
                        "Firebase_update",
                        "updateLocation: remove location failed at $currentCity\n"
                    )

                }
        }
    }

    var locationSource = LocationSource.CITY
    private val driverLocationRootRef = db.getReference(Constants.BOOKED_DRIVER_LOCATION_REF)
    fun updateTripLocation(latitude: Double, longitude: Double) {
        val uid = getUID() ?: return

        // update in the root
        val geoFire: GeoFire = GeoFire(driverLocationRootRef)

        geoFire.setLocation(
            uid, GeoLocation(latitude, longitude)
        ) { key, error ->
            if (error != null) {
                error.toException().printStackTrace()
            }
        }
    }

    suspend fun sourceBasedUpdateLocation(latitude: Double, longitude: Double){
        when(locationSource){
            LocationSource.ROOT -> {
//                removeCityLocation()
                updateTripLocation(latitude,longitude)
            }
            LocationSource.CITY -> {
//                removeTripLocation()
                updateLocation(latitude,longitude)
            }
        }
    }

    fun removeTripLocation() {
        val uid = getUID() ?: return
        driverLocationRootRef.child(uid).removeValue()
            .addOnSuccessListener {
                Log.d(
                    "Firebase_update",
                    "updateLocation: removed trip location"
                )
            }
            .addOnFailureListener { exception ->
                exception.printStackTrace()
                Log.d(
                    "Firebase_update",
                    "updateLocation: remove trip location"
                )

            }
    }
}