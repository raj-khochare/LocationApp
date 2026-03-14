package com.locationapp.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.health.connect.datatypes.ExerciseRoute
import android.location.Geocoder
import android.location.Location
import android.net.Uri
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Adjust
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import com.google.android.gms.location.SettingsClient
import com.locationapp.ui.theme.AccentCyan
import com.locationapp.ui.theme.AccentGreen
import com.locationapp.ui.theme.AccentPurple
import com.locationapp.ui.theme.BackgroundDark
import com.locationapp.ui.theme.CardDark
import com.locationapp.ui.theme.DividerColor
import com.locationapp.ui.theme.TextPrimary
import com.locationapp.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale


data class LocationData(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val altitude: Double,
    val address: String = "Resolving address…",
    val timestamp: Long = System.currentTimeMillis()
)

@Composable
fun LocationScreen() {
    val context = LocalContext.current
    val scope   = rememberCoroutineScope()

    var permissionGranted by remember { mutableStateOf(false) }
    var isLoading        by remember { mutableStateOf(false) }
    var locationData     by remember { mutableStateOf<LocationData?>(null) }
    var errorMessage     by remember { mutableStateOf<String?>(null) }

    // ─── Helper so we don't repeat fetch logic ────────────────────────────────
    fun startFetch() {
        isLoading = true
        fetchLocation(context) { loc, err ->
            isLoading = false
            if (loc != null) {
                locationData = loc
                scope.launch {
                    val addr = resolveAddress(context, loc.latitude, loc.longitude)
                    locationData = loc.copy(address = addr)
                }
            } else {
                errorMessage = err ?: "Unable to fetch location."
            }
        }
    }

    // ─── 1. Location Settings launcher (replaces onActivityResult) ────────────
    val locationSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            // User tapped OK on "Turn on Location?" dialog
            startFetch()
        } else {
            errorMessage = "Location services are disabled."
            isLoading = false
        }
    }

    // ─── 2. Updated checkAndEnableLocation using the launcher ─────────────────
    fun checkAndFetch() {
        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY, 1000L
        ).build()

        val settingsRequest = LocationSettingsRequest.Builder()
            .addLocationRequest(locationRequest)
            .setAlwaysShow(true)
            .build()

        LocationServices.getSettingsClient(context)
            .checkLocationSettings(settingsRequest)
            .addOnSuccessListener {
                // GPS already on — fetch immediately
                startFetch()
            }
            .addOnFailureListener { exception ->
                if (exception is ResolvableApiException) {
                    // Launch "Turn on Location?" system dialog
                    locationSettingsLauncher.launch(
                        IntentSenderRequest.Builder(exception.resolution).build()
                    )
                } else {
                    errorMessage = "Location unavailable on this device."
                    isLoading = false
                }
            }
    }

    // ─── 3. Permission launcher ───────────────────────────────────────────────
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        permissionGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

        if (permissionGranted) {
            checkAndFetch()   // ← permission OK, now check GPS toggle
        } else {
            errorMessage = "Location permission denied."
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        // Subtle radial gradient background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0x1A7C4DFF), Color.Transparent),
                        radius = 900f
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(52.dp))

            // ── Header ──
            AppHeader()

            Spacer(Modifier.height(40.dp))

            // ── Content Area ──
            AnimatedContent(
                targetState = Triple(isLoading, locationData, errorMessage),
                transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(300)) },
                label = "content"
            ) { (loading, data, error) ->
                when {
                    loading -> LoadingState()
                    data != null -> LocationInfoCard(data, context)
                    error != null -> ErrorState(error) {
                        errorMessage = null
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                    else -> IdleState {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                }
            }

            // ── Refresh button when data is shown ──
            if (locationData != null && !isLoading) {
                Spacer(Modifier.height(20.dp))
                RefreshButton {
                    isLoading    = true
                    locationData = null
                    fetchLocation(context) { loc, err ->
                        isLoading = false
                        if (loc != null) {
                            locationData = loc
                            scope.launch {
                                val addr = resolveAddress(context, loc.latitude, loc.longitude)
                                locationData = loc.copy(address = addr)
                            }
                        } else {
                            errorMessage = err
                        }
                    }
                }
            }
        }
    }
}

// ─── Header ──────────────────────────────────────────────────────────────────
@Composable
fun AppHeader() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // Glowing icon
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(
                        Brush.radialGradient(listOf(Color(0x4000E5FF), Color.Transparent)),
                        CircleShape
                    )
            )
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(CardDark, CircleShape)
                    .border(1.dp, AccentCyan.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector  = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint   = AccentCyan,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(
            "GPS Locator",
            fontSize   = 28.sp,
            fontWeight = FontWeight.Bold,
            color      = TextPrimary,
            letterSpacing = (-0.5).sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Real-time location intelligence",
            fontSize = 14.sp,
            color    = TextSecondary
        )
    }
}

// ─── Idle / Permission State ──────────────────────────────────────────────────
@Composable
fun IdleState(onRequest: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(20.dp))

        // Pulsing animation
        val infiniteTransition = rememberInfiniteTransition(label = "pulse")
        val scale by infiniteTransition.animateFloat(
            initialValue = 0.95f,
            targetValue  = 1.05f,
            animationSpec = infiniteRepeatable(tween(1200), RepeatMode.Reverse),
            label = "scale"
        )

        Box(
            modifier = Modifier
                .size(180.dp)
                .scale(scale)
                .background(
                    Brush.radialGradient(listOf(Color(0x2200E5FF), Color.Transparent)),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(130.dp)
                    .background(CardDark, CircleShape)
                    .border(
                        1.dp,
                        Brush.sweepGradient(listOf(AccentCyan, AccentPurple, AccentCyan)),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.MyLocation,
                    contentDescription = null,
                    tint     = AccentCyan,
                    modifier = Modifier.size(48.dp)
                )
            }
        }

        Spacer(Modifier.height(32.dp))

        Text(
            "Tap to get your location",
            fontSize   = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color      = TextPrimary
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "We'll ask for GPS permission\nto pinpoint your coordinates.",
            fontSize  = 14.sp,
            color     = TextSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp
        )

        Spacer(Modifier.height(36.dp))

        GlowButton("Enable Location", Icons.Rounded.GpsFixed, onRequest)
    }
}

// ─── Loading State ────────────────────────────────────────────────────────────
@Composable
fun LoadingState() {
    val infiniteTransition = rememberInfiniteTransition(label = "load")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing)),
        label = "rotation"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(top = 60.dp)
    ) {
        CircularProgressIndicator(
            color       = AccentCyan,
            strokeWidth = 2.dp,
            modifier    = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(24.dp))
        Text("Acquiring GPS signal…", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(8.dp))
        Text("This may take a few seconds", color = TextSecondary, fontSize = 13.sp)
    }
}

// ─── Error State ──────────────────────────────────────────────────────────────
@Composable
fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(top = 40.dp)
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(Color(0x22FF5252), CircleShape)
                .border(1.dp, Color(0x44FF5252), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.LocationOff, null, tint = Color(0xFFFF5252), modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text("Location Unavailable", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(message, color = TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(28.dp))
        GlowButton("Try Again", Icons.Rounded.Refresh, onRetry)
    }
}

// ─── Location Info Card ───────────────────────────────────────────────────────
@Composable
fun LocationInfoCard(data: LocationData, context: Context) {
    val mapsUrl = "https://maps.google.com/?q=${data.latitude},${data.longitude}"

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ── Address Row ──
        InfoCard(
            icon   = Icons.Rounded.Place,
            label  = "Address",
            value  = data.address,
            accent = AccentCyan
        )

        // ── Coordinates Row ──
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoCard(
                icon   = Icons.Rounded.Navigation,
                label  = "Latitude",
                value  = "%.6f°".format(data.latitude),
                accent = AccentPurple,
                modifier = Modifier.weight(1f)
            )
            InfoCard(
                icon   = Icons.Rounded.Explore,
                label  = "Longitude",
                value  = "%.6f°".format(data.longitude),
                accent = AccentPurple,
                modifier = Modifier.weight(1f)
            )
        }

        // ── Accuracy & Altitude ──
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoCard(
                icon   = Icons.Rounded.Adjust,
                label  = "Accuracy",
                value  = "±%.1f m".format(data.accuracy),
                accent = AccentGreen,
                modifier = Modifier.weight(1f)
            )
            InfoCard(
                icon   = Icons.Rounded.Terrain,
                label  = "Altitude",
                value  = "%.1f m".format(data.altitude),
                accent = AccentGreen,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(4.dp))

        // ── View on Map Button ──
        MapLinkButton(mapsUrl, context)
    }
}

// ─── Single Info Card ─────────────────────────────────────────────────────────
@Composable
fun InfoCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(CardDark)
            .border(1.dp, DividerColor, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(accent.copy(alpha = 0.12f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = accent, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text(label, color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp)
            }
            Spacer(Modifier.height(10.dp))
            Text(value, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ─── Map Link Button ──────────────────────────────────────────────────────────
@Composable
fun MapLinkButton(url: String, context: Context) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(listOf(Color(0xFF003D4D), Color(0xFF1A0040)))
            )
            .border(
                1.dp,
                Brush.horizontalGradient(listOf(AccentCyan.copy(0.6f), AccentPurple.copy(0.6f))),
                RoundedCornerShape(16.dp)
            )
            .clickable { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment     = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Rounded.Map, null, tint = AccentCyan, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                "View on Google Maps",
                color      = TextPrimary,
                fontSize   = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.OpenInNew, null, tint = AccentCyan.copy(0.7f), modifier = Modifier.size(16.dp))
        }
    }
}

// ─── Glow Button ─────────────────────────────────────────────────────────────
@Composable
fun GlowButton(text: String, icon: ImageVector, onClick: () -> Unit) {
    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .height(52.dp)
                .width(220.dp)
                .background(
                    Brush.radialGradient(listOf(AccentCyan.copy(0.3f), Color.Transparent)),
                    RoundedCornerShape(26.dp)
                )
        )
        Button(
            onClick = onClick,
            shape   = RoundedCornerShape(26.dp),
            colors  = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B8CC)),
            modifier = Modifier.height(52.dp).widthIn(min = 200.dp)
        ) {
            Icon(icon, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ─── Refresh Button ───────────────────────────────────────────────────────────
@Composable
fun RefreshButton(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape   = RoundedCornerShape(14.dp),
        colors  = ButtonDefaults.outlinedButtonColors(contentColor = AccentCyan),
        border  = androidx.compose.foundation.BorderStroke(1.dp, AccentCyan.copy(0.4f)),
        modifier = Modifier.height(44.dp)
    ) {
        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text("Refresh Location", fontSize = 14.sp)
    }
}

// ─── Location Fetch Helper ────────────────────────────────────────────────────
@SuppressLint("MissingPermission")
fun fetchLocation(context: Context, callback: (LocationData?, String?) -> Unit) {
    val client = LocationServices.getFusedLocationProviderClient(context)

    val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
        .setWaitForAccurateLocation(false)
        .setMinUpdateIntervalMillis(500L)
        .setMaxUpdates(1)
        .build()

    client.requestLocationUpdates(
        request,
        object : LocationCallback() {
            override fun onLocationResult(p0: LocationResult) {
                client.removeLocationUpdates(this)
                val loc: Location? = p0.lastLocation  // ← p0, not result
                // ← android.location.Location, not ExerciseRoute.Location
                if (loc != null) {
                    callback(
                        LocationData(
                            latitude  = loc.latitude,
                            longitude = loc.longitude,
                            accuracy  = loc.accuracy,
                            altitude  = loc.altitude
                        ),
                        null
                    )
                } else {
                    callback(null, "Could not determine location.")
                }
            }
        },
        Looper.getMainLooper()
    )
}

// ─── Reverse Geocoding ────────────────────────────────────────────────────────
suspend fun resolveAddress(context: Context, lat: Double, lng: Double): String =
    withContext(Dispatchers.IO) {
        try {
            val geocoder = Geocoder(context, Locale.getDefault())
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(lat, lng, 1)
            if (!addresses.isNullOrEmpty()) {
                val a = addresses[0]
                buildString {
                    if (!a.subLocality.isNullOrBlank())   { append(a.subLocality);   append(", ") }
                    if (!a.locality.isNullOrBlank())      { append(a.locality);      append(", ") }
                    if (!a.adminArea.isNullOrBlank())     { append(a.adminArea);     append(", ") }
                    if (!a.countryName.isNullOrBlank())   append(a.countryName)
                }.trimEnd(',', ' ').ifBlank { "Address not available" }
            } else "Address not available"
        } catch (e: Exception) {
            "Address lookup failed"
        }
    }

fun checkAndEnableLocation(
    activity: Activity,
    request: LocationRequest,
    onReady: () -> Unit
) {
    val settingsRequest = LocationSettingsRequest.Builder()
        .addLocationRequest(request)
        .setAlwaysShow(true)   // forces the dialog even if partially satisfied
        .build()

    val client: SettingsClient = LocationServices.getSettingsClient(activity)

    client.checkLocationSettings(settingsRequest)
        .addOnSuccessListener {
            // Location is already ON — proceed immediately
            onReady()
        }
        .addOnFailureListener { exception ->
            if (exception is ResolvableApiException) {
                // Shows the system "Turn on Location?" dialog
                exception.startResolutionForResult(activity, 1001)
                // onReady() will be called from onActivityResult after user taps OK
            }
        }
}