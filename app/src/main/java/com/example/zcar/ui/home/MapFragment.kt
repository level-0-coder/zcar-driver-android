package com.example.zcar.ui.home

import android.Manifest
import android.animation.ValueAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.Location
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Looper
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.RelativeLayout
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresPermission
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.activityViewModels
import androidx.navigation.NavController
import androidx.navigation.fragment.findNavController
import com.example.zcar.R
import com.example.zcar.databinding.FragmentMapBinding
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.OnMapReadyCallback
import org.maplibre.android.plugins.annotation.Symbol
import org.maplibre.android.plugins.annotation.SymbolManager
import org.maplibre.android.plugins.annotation.SymbolOptions
import androidx.core.graphics.scale
import com.example.zcar.services.MessagingService
import com.example.zcar.utils.Constants
import com.example.zcar.utils.MapUtils
import com.example.zcar.utils.UserUtils
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property.ICON_ROTATION_ALIGNMENT_MAP
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.iconRotate
import org.maplibre.android.style.layers.PropertyFactory.iconRotationAlignment
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import kotlin.random.Random

class MapFragment : Fragment(), OnMapReadyCallback {
    private var mMapStyle: Style? = null
    private var currentBounds: LatLngBounds? = null
    private var destBounds: LatLngBounds? = null
    private var countDownTimer: CountDownTimer? = null
    val Int.dp: Int
        get() {
            return (requireContext().resources.displayMetrics.density * this).toInt()
        }
    private var currentSymbolTwo: Symbol? = null
    private var destinationSymbolTwo: Symbol? = null
    private var glowLineAnimatorTwo: ValueAnimator? = null
    private var glowLineAnimator: ValueAnimator? = null
    private lateinit var navController: NavController
    private var locationCallback: LocationCallback? = null
    private lateinit var locationRequest: LocationRequest
    private lateinit var fusedLocationProviderClient: FusedLocationProviderClient
    private lateinit var permissionLauncher: ActivityResultLauncher<String>
    private val locationPermissions = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION
    )
    private lateinit var allPermissionsLauncher: ActivityResultLauncher<Array<String>>
    private val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS
        )
    } else {
        arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
        )
    }
    private lateinit var binding: FragmentMapBinding


    // maplibre mapview
    private lateinit var mMap: MapLibreMap
    private lateinit var symbolManager: SymbolManager
    private var currentSymbol: Symbol? = null
    private var pickupSymbol: Symbol? = null
    private var destinationSymbol: Symbol? = null
    private val viewModel: HomeViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        binding = FragmentMapBinding.inflate(inflater, container, false)



        permissionLauncher =
            registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
                if (!isGranted) {
                    requireActivity().finish()
                } else {
                    setupLocationProvider()
                }

            }
        allPermissionsLauncher =
            registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
                if (permissions.all { it.value }) {
                    // granted
                    setupLocationProvider()
                } else {
                    // not granted
                    requireActivity().finish()
                }
            }

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        navController = findNavController()


//        MapLibre.getInstance(requireContext())
        binding.mapView.getMapAsync(this)
    }

    @RequiresPermission(allOf = [Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION])
    private fun setupLocationProvider() {


//        UserUtils.showNotification(
//            requireContext(),
//            Random.nextInt(),
//            "default",
//            "default",
//            null
//        )

        fusedLocationProviderClient =
            LocationServices.getFusedLocationProviderClient(requireContext())

        locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY, 3000L
        ).build()


        fusedLocationProviderClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { location ->
                viewModel.driverOnline(location.latitude, location.longitude)
                ContextCompat.startForegroundService(
                    requireContext(),
                    Intent(requireContext(), MessagingService::class.java)
                )
                viewModel.startListeningToMessages(requireContext())


                val currentMapLocation = LatLng(location)
                val cameraPostion =
                    CameraPosition.Builder().target(currentMapLocation).zoom(17.0)
                        .bearing(0.0).tilt(45.0).build()
                mMap.animateCamera(
                    CameraUpdateFactory.newCameraPosition(cameraPostion), 1000, null
                )
            }

        locationCallback = object : LocationCallback() {

            override fun onLocationResult(result: LocationResult) {
                super.onLocationResult(result)

                val currentPos = result.lastLocation
                currentPos?.let {
                    val updated = viewModel.updateLocation(currentPos, requireContext())
                    val currentMapLocation = if (updated) {
                        LatLng(currentPos.latitude, currentPos.longitude)
                    } else {
                        LatLng(
                            viewModel.currentLocation!!.latitude,
                            viewModel.currentLocation!!.longitude
                        )
                    }
                    // plot on map
                    if (currentSymbol == null) {
                        currentSymbol = symbolManager.create(
                            SymbolOptions()
                                .withLatLng(currentMapLocation)
                                .withIconImage("marker-icon")
                                .withTextField("Your Location")
                                .withTextSize(10f)
                        )

                    } else {
                        currentSymbol!!.latLng = currentMapLocation
                        symbolManager.update(currentSymbol)
                    }

                    val cameraPostion =
                        CameraPosition.Builder().target(currentMapLocation).zoom(17.0)
                            .bearing(0.0).tilt(45.0).build()
//                    mMap.animateCamera(
//                        CameraUpdateFactory.newCameraPosition(cameraPostion), 1000, null
//                    )
                }
            }
        }

        fusedLocationProviderClient.requestLocationUpdates(
            locationRequest, locationCallback!!, Looper.myLooper()
        )

        //            fusedLocationProviderClient.getCurrentLocation(
        //                Priority.PRIORITY_HIGH_ACCURACY,
        //                null
        //            )
        //                .addOnSuccessListener { location ->
        //                    val currentLocation = LatLng(location.latitude, location.longitude)
        //                    mMap.addMarker(
        //                        MarkerOptions().position(currentLocation).title("Current Location")
        //                    )
        //                    mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(currentLocation, 15f))
        //                }
    }


    private fun requestLocationPermission() {
        if (!checkLocationPermission()) {
            if (shouldShowRequestPermissionRationale(locationPermissions[0])) {
                MaterialAlertDialogBuilder(requireContext()).setTitle("Grant Location Permission")
                    .setMessage("This app requires the location permission to display the driver's live location")
                    .setPositiveButton("Grant") { dialog, p1 ->
                        permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }.show()
            } else {
                permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
    }

    private fun checkLocationPermission(): Boolean =
        locationPermissions.all { requireContext().checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    private fun checkPermissions(): Boolean {
        return requiredPermissions.all {
            requireContext().checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestPermissions() {
        if (checkPermissions()) return

        val permissionsNeedingRationale = mutableListOf<String>()
        val permissionsToRequest = mutableListOf<String>()

        requiredPermissions.forEach { permission ->
            if (requireContext().checkSelfPermission(permission)
                != PackageManager.PERMISSION_GRANTED
            ) {
                if (shouldShowRequestPermissionRationale(permission)) {
                    permissionsNeedingRationale.add(permission)
                } else {
                    permissionsToRequest.add(permission)
                }
            }
        }

        if (permissionsNeedingRationale.isNotEmpty()) {
            MaterialAlertDialogBuilder(requireContext()).setTitle("Grant Location Permission")
                .setMessage("Please grant all the permissions to access the app")
                .setPositiveButton("Grant") { dialog, p1 ->
                    val perms = (permissionsToRequest + permissionsNeedingRationale).toTypedArray()
                    allPermissionsLauncher.launch(perms)
                }.show()
        } else {
            allPermissionsLauncher.launch(permissionsToRequest.toTypedArray())
        }

    }

    override fun onMapReady(mapLibreMap: MapLibreMap) {
        mMap = mapLibreMap
        mMap.setStyle(Constants.LOCATION_IQ_STYLE_URL) { style ->
            mMapStyle = style
            symbolManager = SymbolManager(binding.mapView, mMap, style)

            // optional
            symbolManager.iconAllowOverlap = true
            symbolManager.textAllowOverlap = true

            // one
            val routeSource = GeoJsonSource("route-source")
            style.addSource(routeSource)

            val lineLayer = LineLayer("route-layer", "route-source")
            lineLayer.setProperties(
                PropertyFactory.lineWidth(6f),
                PropertyFactory.lineColor(requireContext().getColor(R.color.black))
            )
            style.addLayer(lineLayer)

            val glowRouteSource = GeoJsonSource("glow-route-source")
            style.addSource(glowRouteSource)

            val glowLineLayer = LineLayer("glow-route-layer", "glow-route-source")
            glowLineLayer.setProperties(
                PropertyFactory.lineWidth(6f),
                PropertyFactory.lineColor(requireContext().getColor(R.color.grey))
            )
            style.addLayer(glowLineLayer)

            // two
            val routeSource2 = GeoJsonSource("route-source-two")
            style.addSource(routeSource2)

            val lineLayer2 = LineLayer("route-layer-two", "route-source-two")
            lineLayer2.setProperties(
                PropertyFactory.lineWidth(6f),
                PropertyFactory.lineColor(requireContext().getColor(R.color.black))
            )
            style.addLayer(lineLayer2)

            val glowRouteSource2 = GeoJsonSource("glow-route-source-two")
            style.addSource(glowRouteSource2)

            val glowLineLayer2 = LineLayer("glow-route-layer-two", "glow-route-source-two")
            glowLineLayer2.setProperties(
                PropertyFactory.lineWidth(6f),
                PropertyFactory.lineColor(requireContext().getColor(R.color.grey))
            )
            style.addLayer(glowLineLayer2)


            val original = BitmapFactory.decodeResource(resources, R.drawable.location)
            val scaled = original.scale(50, 50)
            style.addImage(
                "marker-icon",
                scaled
            )

            val carBitmap = BitmapFactory.decodeResource(resources, R.drawable.car_top)
            val scaledCar = carBitmap.scale(140, 140)
            style.addImage("car-icon", scaledCar)

            val circleMarkerBitmap =
                BitmapFactory.decodeResource(resources, R.drawable.location_point)
            val scaledCircleMarker = circleMarkerBitmap.scale(25.dp, 25.dp)
            style.addImage("circle-marker-icon", scaledCircleMarker)


            val geoJsonSource =
                GeoJsonSource("drivers-source", FeatureCollection.fromFeatures(arrayOf()))
            style.addSource(geoJsonSource)


            val carsSymbolLayer = SymbolLayer("drivers-layer", "drivers-source")
            carsSymbolLayer.setProperties(
                iconImage("car-icon"),
                iconRotate(Expression.get("bearing")),
                iconAllowOverlap(true),
                iconIgnorePlacement(true),
                iconRotationAlignment(ICON_ROTATION_ALIGNMENT_MAP)
            )
            style.addLayer(carsSymbolLayer)


//            mMap.cameraPosition =
//                CameraPosition.Builder().target(LatLng(0.0, 0.0)).zoom(1.0).build()

            if (!checkPermissions()) {
                requestPermissions()
            } else {
                if (ActivityCompat.checkSelfPermission(
                        requireContext(),
                        Manifest.permission.ACCESS_FINE_LOCATION
                    ) != PackageManager.PERMISSION_GRANTED || ActivityCompat.checkSelfPermission(
                        requireContext(),
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    return@setStyle
                }
                setupLocationProvider()
            }


            viewModel.customerRouteResult.observe(viewLifecycleOwner) { routeResult ->
                if (!::symbolManager.isInitialized || !::mMap.isInitialized) return@observe
                clearRouteOne()
                routeResult?.let {
                    val coordinates = routeResult.routes[0].geometry.coordinates
                    val lineString = LineString.fromLngLats(
                        coordinates.map {
                            Point.fromLngLat(it[0], it[1])
                        }
                    )


                    binding.routeBound.visibility = View.VISIBLE

                    // update the ride info bottomsheet
                    if (viewModel.rideInfoPanelState.value == false) {

                        viewModel.rideInfoPanelState.value = true
                    }

                    val startLatLng = LatLng(
                        viewModel.pickupLocation!!.lat,
                        viewModel.pickupLocation!!.lon
                    )
                    val endLatLng = LatLng(
                        viewModel.destinationLocation!!.lat,
                        viewModel.destinationLocation!!.lon
                    )

                    mMap.getStyle { style ->
                        val source =
                            style.getSourceAs<GeoJsonSource>("route-source") ?: return@getStyle
                        source.setGeoJson(lineString)

                        val glowSource =
                            style.getSourceAs<GeoJsonSource>("glow-route-source") ?: return@getStyle

//                    glowLineAnimator = ValueAnimator.ofInt(0, coordinates.size - 1).apply {
//                        duration = 4000L
//                        repeatCount = ValueAnimator.INFINITE
//                        interpolator = LinearInterpolator()
//
//                        addUpdateListener { animation ->
//                            val index = animation.animatedValue as Int
//                            val windowSize = 10
//                            val end = minOf(index + windowSize, coordinates.size)
//                            val segment = coordinates.subList(index, end)
//
//                            val glowLineString = LineString.fromLngLats(
//                                segment.map {
//                                    Point.fromLngLat(it[0], it[1])
//                                }
//                            )
//
//                            glowSource.setGeoJson(glowLineString)
//                        }
//                    }
//                    glowLineAnimator?.start()

                        // precompute this once outside the animator, not inside addUpdateListener
                        val segmentDistances = mutableListOf<Double>()
                        var totalRouteLength = 0.0
                        for (i in 1 until coordinates.size) {
                            val result = FloatArray(1)
                            Location.distanceBetween(
                                coordinates[i - 1][1], coordinates[i - 1][0],
                                coordinates[i][1], coordinates[i][0],
                                result
                            )
                            segmentDistances.add(result[0].toDouble())
                            totalRouteLength += result[0]
                        }

                        val glowLengthMeters = 300.0

                        glowLineAnimator =
                            ValueAnimator.ofFloat(0f, totalRouteLength.toFloat()).apply {
                                duration = 4000L
                                repeatCount = ValueAnimator.INFINITE
                                interpolator = LinearInterpolator()

                                addUpdateListener { animation ->
                                    val headDistance = animation.animatedValue as Float

                                    // find the interpolated point at a given distance along the route
                                    fun pointAtDistance(targetDist: Double): List<Double> {
                                        var accumulated = 0.0
                                        for (i in segmentDistances.indices) {
                                            val segLen = segmentDistances[i]
                                            if (accumulated + segLen >= targetDist) {
                                                val t = (targetDist - accumulated) / segLen
                                                val lon =
                                                    coordinates[i][0] + t * (coordinates[i + 1][0] - coordinates[i][0])
                                                val lat =
                                                    coordinates[i][1] + t * (coordinates[i + 1][1] - coordinates[i][1])
                                                return listOf(lon, lat)
                                            }
                                            accumulated += segLen
                                        }
                                        return coordinates.last()
                                    }

                                    val tailDistance =
                                        (headDistance - glowLengthMeters).coerceAtLeast(0.0)

                                    // collect all route points between tail and head, plus interpolated endpoints
                                    val segment = mutableListOf<List<Double>>()
                                    segment.add(pointAtDistance(tailDistance))

                                    var accumulated = 0.0
                                    for (i in segmentDistances.indices) {
                                        val segStart = accumulated
                                        val segEnd = accumulated + segmentDistances[i]

                                        if (segEnd > tailDistance && segStart < headDistance) {
                                            // this segment falls within our window, include its end point if before head
                                            if (segEnd < headDistance) {
                                                segment.add(coordinates[i + 1])
                                            }
                                        }
                                        accumulated += segmentDistances[i]
                                        if (accumulated >= headDistance) break
                                    }

                                    segment.add(pointAtDistance(headDistance.toDouble()))

                                    val glowLineString = LineString.fromLngLats(
                                        segment.map { Point.fromLngLat(it[0], it[1]) }
                                    )
                                    glowSource.setGeoJson(glowLineString)
                                }
                            }
                        glowLineAnimator?.start()


//                    val originBitmap = MapUtils.createOriginSymbol(
//                        requireContext(),
//                        (routeResult.routes[0].duration / 60).toInt(),
//                        viewModel.pickupLocation!!.display_place
//                    )
                        val destinationBitmap = MapUtils.createOriginSymbol(
                            requireContext(),
                            (routeResult.routes[0].duration / 60).toInt(),
                            viewModel.destinationLocation!!.display_place
                        )

//                    style.addImage("origin-marker", originBitmap)
                        style.addImage("destination-marker", destinationBitmap)

//                    if (pickupSymbol == null) {
//                        pickupSymbol = symbolManager.create(
//                            SymbolOptions()
//                                .withLatLng(startLatLng)
//                                .withIconImage("origin-marker")
//                                .withTextSize(10f)
//                        )
//
//                    } else {
//                        pickupSymbol!!.latLng = startLatLng
//                        symbolManager.update(pickupSymbol)
//                    }


                        if (destinationSymbol == null) {
                            destinationSymbol = symbolManager.create(
                                SymbolOptions()
                                    .withLatLng(endLatLng)
                                    .withIconImage("destination-marker")
                                    .withTextSize(10f)
                            )

                        } else {
                            destinationSymbol!!.latLng = endLatLng
                            symbolManager.update(destinationSymbol)
                        }

                        destBounds = LatLngBounds.Builder().apply {
                            coordinates.forEach {
                                include(LatLng(it[1], it[0]))
                            }
                        }.build()
//                        mMap.animateCamera(CameraUpdateFactory.newLatLngBounds(destBounds!!, 100))
                    }


                }
            }

            viewModel.currentToPickupRouteResult.observe(viewLifecycleOwner) { routeResult ->
                if (!::symbolManager.isInitialized || !::mMap.isInitialized) return@observe
                clearRouteTwo()
                routeResult?.let {
                    val coordinates = routeResult.routes[0].geometry.coordinates
                    val lineString = LineString.fromLngLats(
                        coordinates.map {
                            Point.fromLngLat(it[0], it[1])
                        }
                    )


                    binding.routeBound.visibility = View.VISIBLE


                    val startLatLng = LatLng(coordinates.first()[1], coordinates.first()[0])
                    val endLatLng = LatLng(
                        viewModel.pickupLocation!!.lat,
                        viewModel.pickupLocation!!.lon
                    )

                    mMap.getStyle { style ->
                        val source =
                            style.getSourceAs<GeoJsonSource>("route-source-two") ?: return@getStyle
                        source.setGeoJson(lineString)

                        val glowSource =
                            style.getSourceAs<GeoJsonSource>("glow-route-source-two")
                                ?: return@getStyle

//                    glowLineAnimatorTwo = ValueAnimator.ofInt(0, coordinates.size - 1).apply {
//                        duration = 4000L
//                        repeatCount = ValueAnimator.INFINITE
//                        interpolator = LinearInterpolator()
//
//                        addUpdateListener { animation ->
//                            val index = animation.animatedValue as Int
//                            val windowSize = 10
//                            val end = minOf(index + windowSize, coordinates.size)
//                            val segment = coordinates.subList(index, end)
//
//                            val glowLineString = LineString.fromLngLats(
//                                segment.map {
//                                    Point.fromLngLat(it[0], it[1])
//                                }
//                            )
//
//                            glowSource.setGeoJson(glowLineString)
//                        }
//                    }
//                    glowLineAnimatorTwo?.start()

                        // precompute this once outside the animator, not inside addUpdateListener
                        val segmentDistances = mutableListOf<Double>()
                        var totalRouteLength = 0.0
                        for (i in 1 until coordinates.size) {
                            val result = FloatArray(1)
                            Location.distanceBetween(
                                coordinates[i - 1][1], coordinates[i - 1][0],
                                coordinates[i][1], coordinates[i][0],
                                result
                            )
                            segmentDistances.add(result[0].toDouble())
                            totalRouteLength += result[0]
                        }

                        val glowLengthMeters = 300.0

                        glowLineAnimatorTwo =
                            ValueAnimator.ofFloat(0f, totalRouteLength.toFloat()).apply {
                                duration = 4000L
                                repeatCount = ValueAnimator.INFINITE
                                interpolator = LinearInterpolator()

                                addUpdateListener { animation ->
                                    val headDistance = animation.animatedValue as Float

                                    // find the interpolated point at a given distance along the route
                                    fun pointAtDistance(targetDist: Double): List<Double> {
                                        var accumulated = 0.0
                                        for (i in segmentDistances.indices) {
                                            val segLen = segmentDistances[i]
                                            if (accumulated + segLen >= targetDist) {
                                                val t = (targetDist - accumulated) / segLen
                                                val lon =
                                                    coordinates[i][0] + t * (coordinates[i + 1][0] - coordinates[i][0])
                                                val lat =
                                                    coordinates[i][1] + t * (coordinates[i + 1][1] - coordinates[i][1])
                                                return listOf(lon, lat)
                                            }
                                            accumulated += segLen
                                        }
                                        return coordinates.last()
                                    }

                                    val tailDistance =
                                        (headDistance - glowLengthMeters).coerceAtLeast(0.0)

                                    // collect all route points between tail and head, plus interpolated endpoints
                                    val segment = mutableListOf<List<Double>>()
                                    segment.add(pointAtDistance(tailDistance))

                                    var accumulated = 0.0
                                    for (i in segmentDistances.indices) {
                                        val segStart = accumulated
                                        val segEnd = accumulated + segmentDistances[i]

                                        if (segEnd > tailDistance && segStart < headDistance) {
                                            // this segment falls within our window, include its end point if before head
                                            if (segEnd < headDistance) {
                                                segment.add(coordinates[i + 1])
                                            }
                                        }
                                        accumulated += segmentDistances[i]
                                        if (accumulated >= headDistance) break
                                    }

                                    segment.add(pointAtDistance(headDistance.toDouble()))

                                    val glowLineString = LineString.fromLngLats(
                                        segment.map { Point.fromLngLat(it[0], it[1]) }
                                    )
                                    glowSource.setGeoJson(glowLineString)
                                }
                            }
                        glowLineAnimatorTwo?.start()


                        val pickupPointBitmap = MapUtils.createOriginSymbol(
                            requireContext(),
                            (routeResult.routes[0].duration / 60).toInt(),
                            viewModel.pickupLocation!!.display_place
                        )

                        style.addImage("destination-marker-two", pickupPointBitmap)

                        if (currentSymbolTwo == null) {
                            currentSymbolTwo = symbolManager.create(
                                SymbolOptions()
                                    .withLatLng(startLatLng)
                                    .withIconImage("circle-marker-icon")
                            )
                        } else {
                            currentSymbolTwo!!.latLng = startLatLng
                            symbolManager.update(currentSymbolTwo)
                        }


                        if (destinationSymbolTwo == null) {
                            destinationSymbolTwo = symbolManager.create(
                                SymbolOptions()
                                    .withLatLng(endLatLng)
                                    .withIconImage("destination-marker-two")
                            )
                        } else {
                            destinationSymbolTwo!!.latLng = endLatLng
                            symbolManager.update(destinationSymbolTwo)
                        }

                        currentBounds = LatLngBounds.Builder().apply {
                            coordinates.forEach {
                                include(LatLng(it[1], it[0]))
                            }
                        }.build()
                        if (viewModel.firstTimeZoom) {
                            setBounds()
                            viewModel.firstTimeZoom = false
                        }
                    }


                }
            }

            viewModel.buttonLayoutState.observe(viewLifecycleOwner) { show ->
                if (!::symbolManager.isInitialized || !::mMap.isInitialized) return@observe
                if (show) {
                    binding.buttonOverlay.visibility = View.VISIBLE
                    countDownTimer = object :
                        CountDownTimer(
                            Constants.RIDE_REQUEST_TIMEOUT_SECONDS * 1000.toLong(),
                            1000
                        ) {
                        override fun onFinish() {
                            binding.buttonOverlay.visibility = View.GONE
                            clearRouteOne()
                            clearRouteTwo()
                        }

                        override fun onTick(millisUntilFinished: Long) {
                            val remainingTimeInSeconds = (millisUntilFinished / 1000).toInt()
                            binding.accept.text = "Accept ${remainingTimeInSeconds}s"
                        }
                    }
                    countDownTimer?.start()
                } else {
                    binding.buttonOverlay.visibility = View.GONE
                    countDownTimer?.cancel()
                }
            }

            viewModel.rideInfoPanelState.observe(viewLifecycleOwner) { show ->
                val layoutParams = binding.currentPin.layoutParams as RelativeLayout.LayoutParams

                if (show) {

                    binding.fromPlace.text = viewModel.pickupLocation!!.display_place
                    binding.fromAddress.text = viewModel.pickupLocation!!.display_address

                    binding.toPlace.text = viewModel.destinationLocation!!.display_place
                    binding.toAddress.text = viewModel.destinationLocation!!.display_address


                    binding.rideInfoPanel.visibility = View.VISIBLE
                    layoutParams.removeRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
                    layoutParams.addRule(RelativeLayout.ABOVE, R.id.rideInfoPanel)
                } else {
                    binding.rideInfoPanel.visibility = View.GONE
                    layoutParams.removeRule(RelativeLayout.ABOVE)
                    layoutParams.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
                }
            }

            binding.routeBound.setOnClickListener {
                setBounds()
            }

            binding.currentPin.setOnClickListener {
                if (!::symbolManager.isInitialized || !::mMap.isInitialized) return@setOnClickListener
                val currentLocationInstance = viewModel.currentLocation
                currentLocationInstance?.let {
                    val currentLatLng =
                        LatLng(currentLocationInstance.latitude, currentLocationInstance.longitude)
                    mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(currentLatLng, 17.0))
                }
            }

            binding.fromPin.setOnClickListener {
                if (!::symbolManager.isInitialized || !::mMap.isInitialized) return@setOnClickListener
                val pickupLocationInstance = viewModel.pickupLocation
                pickupLocationInstance?.let {
                    val pickupLatLng =
                        LatLng(pickupLocationInstance.lat, pickupLocationInstance.lon)
                    mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(pickupLatLng, 17.0))
                }
            }

            binding.toPin.setOnClickListener {
                if (!::symbolManager.isInitialized || !::mMap.isInitialized) return@setOnClickListener
                val destinationLocationInstance = viewModel.destinationLocation
                destinationLocationInstance?.let {
                    val pickupLatLng =
                        LatLng(destinationLocationInstance.lat, destinationLocationInstance.lon)
                    mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(pickupLatLng, 17.0))
                }
            }

            binding.accept.setOnClickListener {
                viewModel.sendAccept()
                countDownTimer?.cancel()
            }
            binding.decline.setOnClickListener {
                clearRouteOne()
                clearRouteTwo()
                viewModel.sendReject()
                countDownTimer?.cancel()
            }
        }


    }

    private fun setBounds() {
        val currentBoundsInstance = currentBounds
        val destBoundsInstance = destBounds
        val fullBounds = LatLngBounds.Builder()

        if (destBoundsInstance != null) {
            fullBounds.apply {
                include(destBoundsInstance.northEast)
                include(destBoundsInstance.southWest)
            }
        }
        if (currentBoundsInstance != null) {
            fullBounds.apply {
                include(currentBoundsInstance.northEast)
                include(currentBoundsInstance.southWest)
            }
        }
        val bottomPadding = binding.rideInfoPanel.height
        mMap.animateCamera(
            CameraUpdateFactory.newLatLngBounds(
                fullBounds.build(),
                paddingBottom = bottomPadding,
                paddingTop = 100,
                paddingLeft = 100,
                paddingRight = 100
            )
        )
    }

    fun stopLocationCallback() {
        locationCallback?.let {
            fusedLocationProviderClient.removeLocationUpdates(it)
        }
        locationCallback = null
    }

    override fun onDestroyView() {
        if (::symbolManager.isInitialized) {
            clearRouteOne()
            clearRouteTwo()
        }
        super.onDestroyView()
    }

    override fun onStart() {
        super.onStart()
        binding.mapView.onStart()
    }

    override fun onResume() {
        viewModel.currentLocation = null
        viewModel.lastNRawGpsPoints.clear()
        super.onResume()
        binding.mapView.onResume()
    }

    override fun onPause() {
        binding.mapView.onPause()
        super.onPause()
    }

    override fun onStop() {
//        stopLocationCallback()
        binding.mapView.onStop()
        super.onStop()
    }

    override fun onLowMemory() {
        binding.mapView.onLowMemory()
        super.onLowMemory()
    }

    override fun onDestroy() {
//        stopLocationCallback()
        clearRouteOne()
        clearRouteTwo()
        binding.mapView.onDestroy()
        glowLineAnimator?.cancel()
        requireContext().stopService(Intent(requireContext(), MessagingService::class.java))
        countDownTimer?.cancel()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        binding.mapView.onSaveInstanceState(outState)
        super.onSaveInstanceState(outState)
    }

    private fun clearRouteOne() {
        binding.routeBound.visibility = View.GONE
        destBounds = null

        glowLineAnimator?.cancel()
        glowLineAnimator = null

        destinationSymbol?.let { symbolManager.delete(it) }
        destinationSymbol = null

//        mMap.getStyle { style ->
//            style.getSourceAs<GeoJsonSource>("route-source")
//                ?.setGeoJson(FeatureCollection.fromFeatures(arrayOf()))
//            style.getSourceAs<GeoJsonSource>("glow-route-source")
//                ?.setGeoJson(FeatureCollection.fromFeatures(arrayOf()))
//        }
        mMapStyle?.getSourceAs<GeoJsonSource>("route-source")
            ?.setGeoJson(FeatureCollection.fromFeatures(arrayOf()))
        mMapStyle?.getSourceAs<GeoJsonSource>("glow-route-source")
            ?.setGeoJson(FeatureCollection.fromFeatures(arrayOf()))
    }

    private fun clearRouteTwo() {
        binding.routeBound.visibility = View.GONE
        currentBounds = null

        glowLineAnimatorTwo?.cancel()
        glowLineAnimatorTwo = null

        destinationSymbolTwo?.let { symbolManager.delete(it) }
        destinationSymbolTwo = null
        currentSymbolTwo?.let { symbolManager.delete(it) }
        currentSymbolTwo = null

//        mMap.getStyle { style ->
//            style.getSourceAs<GeoJsonSource>("route-source-two")
//                ?.setGeoJson(FeatureCollection.fromFeatures(arrayOf()))
//            style.getSourceAs<GeoJsonSource>("glow-route-source-two")
//                ?.setGeoJson(FeatureCollection.fromFeatures(arrayOf()))
//        }
        mMapStyle?.getSourceAs<GeoJsonSource>("route-source-two")
            ?.setGeoJson(FeatureCollection.fromFeatures(arrayOf()))
        mMapStyle?.getSourceAs<GeoJsonSource>("glow-route-source-two")
            ?.setGeoJson(FeatureCollection.fromFeatures(arrayOf()))
    }
}