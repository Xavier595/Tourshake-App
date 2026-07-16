package com.example.tourshake

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import kotlin.math.sqrt

class MainActivity : ComponentActivity(), SensorEventListener {

    private lateinit var sensorManager: SensorManager

    private var shakeAction: (() -> Unit)? = null

    private var lastShakeTime = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sensorManager =
            getSystemService(SENSOR_SERVICE) as SensorManager

        setContent {
            TourShakeApp(
                context = this,
                registerShake = { action ->
                    shakeAction = action
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()

        val accelerometer =
            sensorManager.getDefaultSensor(
                Sensor.TYPE_ACCELEROMETER
            )

        if (accelerometer != null) {
            sensorManager.registerListener(
                this,
                accelerometer,
                SensorManager.SENSOR_DELAY_NORMAL
            )
        }
    }

    override fun onPause() {
        super.onPause()

        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val values = event?.values ?: return

        val acceleration = sqrt(
            values[0] * values[0] +
                    values[1] * values[1] +
                    values[2] * values[2]
        )

        val currentTime = System.currentTimeMillis()

        if (
            acceleration > 15 &&
            currentTime - lastShakeTime > 1200
        ) {
            lastShakeTime = currentTime
            shakeAction?.invoke()
        }
    }

    override fun onAccuracyChanged(
        sensor: Sensor?,
        accuracy: Int
    ) {

    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourShakeApp(
    context: Context,
    registerShake: (() -> Unit) -> Unit
) {
    val fusedLocationClient = remember {
        LocationServices.getFusedLocationProviderClient(context)
    }

    var location by remember {
        mutableStateOf<LatLng?>(null)
    }

    var selectedPlace by remember {
        mutableStateOf<Place?>(null)
    }

    var radiusKm by remember {
        mutableStateOf(2f)
    }

    var status by remember {
        mutableStateOf("Shake the phone to search...")
    }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val locationPermissionLauncher =
        rememberLauncherForActivityResult(
            contract =
                ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->

            val fineLocationGranted =
                permissions[
                    Manifest.permission.ACCESS_FINE_LOCATION
                ] == true

            val coarseLocationGranted =
                permissions[
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ] == true

            hasLocationPermission =
                fineLocationGranted || coarseLocationGranted

            status =
                if (hasLocationPermission) {
                    "Location permission granted."
                } else {
                    "Location permission not granted."
                }
        }

    LaunchedEffect(Unit) {
        if (!hasLocationPermission) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(hasLocationPermission) {
        if (!hasLocationPermission) {
            return@LaunchedEffect
        }

        val fineLocationGranted =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        val coarseLocationGranted =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        if (fineLocationGranted || coarseLocationGranted) {
            fusedLocationClient.lastLocation
                .addOnSuccessListener { currentLocation: Location? ->

                    if (currentLocation != null) {
                        location = LatLng(
                            currentLocation.latitude,
                            currentLocation.longitude
                        )

                        status =
                            "Shake the phone to search..."
                    } else {
                        status =
                            "Location unavailable. Enable GPS and try again."
                    }
                }
                .addOnFailureListener {
                    status =
                        "Could not obtain the current location."
                }
        }
    }

    SideEffect {
        registerShake {
            if (!hasLocationPermission) {
                status =
                    "Location permission is required."

                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )

                return@registerShake
            }

            val currentLocation = location

            if (currentLocation == null) {
                status =
                    "Location unavailable. Enable GPS and try again."

                return@registerShake
            }

            status =
                "Searching for tourist places..."

            val radiusMeters =
                (radiusKm * 1000).toInt()

            fetchNearbyPlaces(
                context = context,
                location = currentLocation,
                radius = radiusMeters
            ) { places ->

                if (places.isNotEmpty()) {
                    selectedPlace = places.random()

                    status =
                        "Place found: ${selectedPlace?.name}"
                } else {
                    status =
                        "No places found within this radius."
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "TourShake",
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    ) { paddingValues ->

        Column(
            modifier = Modifier
                .padding(paddingValues)
                .padding(12.dp)
                .verticalScroll(
                    rememberScrollState()
                ),
            horizontalAlignment =
                Alignment.CenterHorizontally
        ) {
            Text(
                text =
                    "Search radius: ${radiusKm.toInt()} km"
            )

            Slider(
                value = radiusKm,
                onValueChange = { newRadius ->
                    radiusKm = newRadius
                },
                valueRange = 1f..10f,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(
                modifier = Modifier.height(8.dp)
            )

            Text(text = status)

            Spacer(
                modifier = Modifier.height(8.dp)
            )

            val mapProperties =
                MapProperties(
                    isMyLocationEnabled =
                        hasLocationPermission
                )

            val mapUiSettings =
                MapUiSettings(
                    myLocationButtonEnabled =
                        hasLocationPermission
                )

            val cameraPositionState =
                rememberCameraPositionState()

            GoogleMap(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .clip(
                        RoundedCornerShape(16.dp)
                    ),
                properties = mapProperties,
                uiSettings = mapUiSettings,
                cameraPositionState =
                    cameraPositionState
            ) {
                selectedPlace?.let { place ->

                    Marker(
                        state = MarkerState(
                            position = LatLng(
                                place.lat,
                                place.lng
                            )
                        ),
                        title = place.name,
                        snippet = place.address,
                        icon =
                            BitmapDescriptorFactory
                                .defaultMarker(
                                    BitmapDescriptorFactory
                                        .HUE_RED
                                )
                    )

                    LaunchedEffect(place.placeId) {
                        cameraPositionState.animate(
                            update =
                                CameraUpdateFactory
                                    .newLatLngZoom(
                                        LatLng(
                                            place.lat,
                                            place.lng
                                        ),
                                        14f
                                    ),
                            durationMs = 1000
                        )
                    }
                }
            }

            Spacer(
                modifier = Modifier.height(12.dp)
            )

            selectedPlace?.let { place ->

                Text(
                    text = place.name,
                    style =
                        MaterialTheme.typography.titleLarge
                )

                Text(
                    text = place.address,
                    style =
                        MaterialTheme.typography.bodyMedium
                )

                var showFullImage by remember(
                    place.placeId
                ) {
                    mutableStateOf(false)
                }

                var showInfo by remember(
                    place.placeId
                ) {
                    mutableStateOf(false)
                }

                var placeDescription by remember(
                    place.placeId
                ) {
                    mutableStateOf(
                        "Loading description..."
                    )
                }

                place.photoUrl?.let { photoUrl ->

                    AsyncImage(
                        model = photoUrl,
                        contentDescription =
                            "Place image",
                        contentScale =
                            ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(
                                RoundedCornerShape(
                                    12.dp
                                )
                            )
                            .clickable {
                                showFullImage = true
                            }
                    )
                }

                Spacer(
                    modifier = Modifier.height(10.dp)
                )

                Button(
                    onClick = {
                        showInfo = true
                        placeDescription =
                            "Loading description..."

                        fetchPlaceDetails(
                            placeId = place.placeId
                        ) { description ->

                            placeDescription =
                                description
                                    ?: "An interesting tourist place to visit."
                        }
                    },
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor =
                                Color(0xFF7B3EFF)
                        )
                ) {
                    Text(
                        text = "View information",
                        color = Color.White
                    )
                }

                Spacer(
                    modifier = Modifier.height(10.dp)
                )

                Button(
                    onClick = {
                        val navigationUri =
                            Uri.parse("google.navigation:q=${place.lat},${place.lng}")

                        val mapIntent =
                            Intent(
                                Intent.ACTION_VIEW,
                                navigationUri
                            ).apply {
                                setPackage(
                                    "com.google.android.apps.maps"
                                )
                            }

                        try {
                            context.startActivity(
                                mapIntent
                            )
                        } catch (
                            exception: Exception
                        ) {
                            Toast.makeText(
                                context,
                                "Google Maps is not installed.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                ) {
                    Text(text = "Start route")
                }

                if (showFullImage) {
                    Dialog(
                        onDismissRequest = {
                            showFullImage = false
                        }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Color.Black
                                )
                                .clickable {
                                    showFullImage =
                                        false
                                },
                            contentAlignment =
                                Alignment.Center
                        ) {
                            AsyncImage(
                                model =
                                    place.photoUrl,
                                contentDescription =
                                    "Full image",
                                contentScale =
                                    ContentScale.Fit,
                                modifier =
                                    Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                if (showInfo) {
                    Dialog(
                        onDismissRequest = {
                            showInfo = false
                        }
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                                .clip(
                                    RoundedCornerShape(
                                        16.dp
                                    )
                                ),
                            color = Color.White,
                            shadowElevation = 8.dp
                        ) {
                            Column(
                                modifier =
                                    Modifier.padding(
                                        16.dp
                                    ),
                                horizontalAlignment =
                                    Alignment
                                        .CenterHorizontally
                            ) {
                                Text(
                                    text = place.name,
                                    fontWeight =
                                        FontWeight.Bold,
                                    fontSize = 20.sp
                                )

                                Spacer(
                                    modifier =
                                        Modifier.height(
                                            8.dp
                                        )
                                )

                                Text(
                                    text =
                                        place.address,
                                    textAlign =
                                        TextAlign.Center
                                )

                                Spacer(
                                    modifier =
                                        Modifier.height(
                                            8.dp
                                        )
                                )

                                Text(
                                    text =
                                        placeDescription,
                                    textAlign =
                                        TextAlign.Center
                                )

                                Spacer(
                                    modifier =
                                        Modifier.height(
                                            12.dp
                                        )
                                )

                                Button(
                                    onClick = {
                                        showInfo = false
                                    }
                                ) {
                                    Text(text = "Close")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

data class Place(
    val name: String,
    val address: String,
    val lat: Double,
    val lng: Double,
    val photoUrl: String? = null,
    val placeId: String
)

fun fetchNearbyPlaces(
    context: Context,
    location: LatLng,
    radius: Int,
    onResult: (List<Place>) -> Unit
) {
    val apiKey =
        BuildConfig.MAPS_API_KEY

    val url =
        "https://maps.googleapis.com/maps/api/place/nearbysearch/json" +
                "?location=${location.latitude},${location.longitude}" +
                "&radius=$radius" +
                "&type=tourist_attraction" +
                "&key=$apiKey"

    CoroutineScope(
        Dispatchers.IO
    ).launch {
        try {
            val responseText =
                URL(url).readText()

            val json =
                JSONObject(responseText)

            val apiStatus =
                json.optString("status")

            if (
                apiStatus != "OK" &&
                apiStatus != "ZERO_RESULTS"
            ) {
                val errorMessage =
                    json.optString(
                        "error_message",
                        "Google Places error: $apiStatus"
                    )

                throw IllegalStateException(
                    errorMessage
                )
            }

            val places =
                mutableListOf<Place>()

            val results =
                json.optJSONArray("results")

            if (results != null) {
                for (
                index in
                0 until results.length()
                ) {
                    val item =
                        results.getJSONObject(
                            index
                        )

                    val businessStatus =
                        item.optString(
                            "business_status",
                            ""
                        )

                    if (
                        businessStatus
                            .isNotEmpty() &&
                        businessStatus !=
                        "OPERATIONAL"
                    ) {
                        continue
                    }

                    val types =
                        item.optJSONArray(
                            "types"
                        ) ?: continue

                    val validTypes =
                        listOf(
                            "tourist_attraction",
                            "point_of_interest",
                            "museum",
                            "park",
                            "art_gallery",
                            "church",
                            "mosque",
                            "hindu_temple"
                        )

                    val isTouristic =
                        (
                                0 until
                                        types.length()
                                ).any { typeIndex ->

                                types.optString(
                                    typeIndex
                                ) in validTypes
                            }

                    if (!isTouristic) {
                        continue
                    }

                    val name =
                        item.getString("name")

                    val address =
                        item.optString(
                            "vicinity",
                            ""
                        )

                    val coordinates =
                        item
                            .getJSONObject(
                                "geometry"
                            )
                            .getJSONObject(
                                "location"
                            )

                    val latitude =
                        coordinates.getDouble(
                            "lat"
                        )

                    val longitude =
                        coordinates.getDouble(
                            "lng"
                        )

                    val placeId =
                        item.getString(
                            "place_id"
                        )

                    val photoReference =
                        item
                            .optJSONArray(
                                "photos"
                            )
                            ?.optJSONObject(0)
                            ?.optString(
                                "photo_reference"
                            )
                            ?.takeIf {
                                it.isNotBlank()
                            }

                    val photoUrl =
                        photoReference?.let {
                            "https://maps.googleapis.com/maps/api/place/photo" +
                                    "?maxwidth=400" +
                                    "&photoreference=$it" +
                                    "&key=$apiKey"
                        }

                    places.add(
                        Place(
                            name = name,
                            address = address,
                            lat = latitude,
                            lng = longitude,
                            photoUrl =
                                photoUrl,
                            placeId =
                                placeId
                        )
                    )
                }
            }

            withContext(
                Dispatchers.Main
            ) {
                onResult(places)
            }
        } catch (
            exception: Exception
        ) {
            exception.printStackTrace()

            withContext(
                Dispatchers.Main
            ) {
                Toast.makeText(
                    context,
                    exception.message
                        ?: "Error fetching places",
                    Toast.LENGTH_LONG
                ).show()

                onResult(emptyList())
            }
        }
    }
}

fun fetchPlaceDetails(
    placeId: String,
    onResult: (String?) -> Unit
) {
    val apiKey =
        BuildConfig.MAPS_API_KEY

    val url =
        "https://maps.googleapis.com/maps/api/place/details/json" +
                "?place_id=$placeId" +
                "&fields=name,formatted_address,editorial_summary" +
                "&key=$apiKey"

    CoroutineScope(
        Dispatchers.IO
    ).launch {
        try {
            val responseText =
                URL(url).readText()

            val json =
                JSONObject(responseText)

            val apiStatus =
                json.optString("status")

            if (apiStatus != "OK") {
                val errorMessage =
                    json.optString(
                        "error_message",
                        "Google Places error: $apiStatus"
                    )

                throw IllegalStateException(
                    errorMessage
                )
            }

            val result =
                json.optJSONObject("result")

            val name =
                result
                    ?.optString("name")
                    ?.takeIf {
                        it.isNotBlank()
                    }
                    ?: "Tourist place"

            val address =
                result
                    ?.optString(
                        "formatted_address"
                    )
                    ?.takeIf {
                        it.isNotBlank()
                    }
                    ?: "this area"

            val summary =
                result
                    ?.optJSONObject(
                        "editorial_summary"
                    )
                    ?.optString(
                        "overview"
                    )
                    ?.takeIf {
                        it.isNotBlank()
                    }

            withContext(
                Dispatchers.Main
            ) {
                if (summary != null) {
                    onResult(summary)
                } else {
                    generateDescription(
                        placeName = name,
                        placeAddress =
                            address,
                        onResult =
                            onResult
                    )
                }
            }
        } catch (
            exception: Exception
        ) {
            exception.printStackTrace()

            withContext(
                Dispatchers.Main
            ) {
                generateDescription(
                    placeName =
                        "Tourist place",
                    placeAddress =
                        "this area",
                    onResult =
                        onResult
                )
            }
        }
    }
}

fun generateDescription(
    placeName: String,
    placeAddress: String,
    onResult: (String) -> Unit
) {
    onResult(
        "$placeName is a point of interest located in $placeAddress. " +
                "Check local sources for opening hours, visitor information " +
                "and its main attractions."
    )
}