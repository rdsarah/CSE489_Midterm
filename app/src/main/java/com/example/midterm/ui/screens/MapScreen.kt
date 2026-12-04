package com.example.midterm.ui.screens

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.midterm.BuildConfig
import com.example.midterm.data.local.LandmarkEntity
import com.example.midterm.ui.viewmodel.MapViewModel
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

// MapTiler Streets XYZ Raster Tile Source
val MapTilerTileSource: ITileSource = XYTileSource(
    "MapTilerStreets",
    0, 19, 256,
    ".png?key=${BuildConfig.MAPTILER_API_KEY}",
    arrayOf("https://api.maptiler.com/maps/streets-v4/256/"),
    "© MapTiler © OpenStreetMap contributors"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(viewModel: MapViewModel) {
    val context = LocalContext.current
    val landmarks by viewModel.landmarks.collectAsState(initial = emptyList())
    val selectedLandmark by viewModel.selectedLandmark.collectAsState()
    val isVisiting by viewModel.isVisiting.collectAsState()
    val userLat by viewModel.userLat.collectAsState()
    val userLon by viewModel.userLon.collectAsState()

    var hasLocationPermission by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        hasLocationPermission = fineGranted || coarseGranted
        if (hasLocationPermission) {
            viewModel.fetchUserLocation()
        }
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    val mapView = remember {
        MapView(context).apply {
            setTileSource(MapTilerTileSource)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.ALWAYS)
            controller.setZoom(7.5)
            controller.setCenter(GeoPoint(23.8103, 90.4125)) // Bangladesh Center

            // Display visible MapTiler & OpenStreetMap copyright attribution
            val copyrightOverlay = CopyrightOverlay(context).apply {
                setTextSize(11)
                setCopyrightNotice("© MapTiler © OpenStreetMap contributors")
            }
            overlays.add(copyrightOverlay)
        }
    }

    // Bind MapView lifecycle to Compose lifecycle
    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose {
            mapView.onPause()
        }
    }

    val myLocationOverlay = remember(mapView) {
        MyLocationNewOverlay(GpsMyLocationProvider(context), mapView).apply {
            enableMyLocation()
        }
    }

    DisposableEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            if (!mapView.overlays.contains(myLocationOverlay)) {
                mapView.overlays.add(myLocationOverlay)
            }
            myLocationOverlay.enableMyLocation()
        }
        onDispose {
            myLocationOverlay.disableMyLocation()
        }
    }

    // Smoothly animate map camera when a landmark is selected
    LaunchedEffect(selectedLandmark) {
        selectedLandmark?.let { landmark ->
            mapView.controller.animateTo(
                GeoPoint(landmark.lat, landmark.lon),
                14.0,
                1000L
            )
        }
    }

    // Update Landmark Markers on Map
    LaunchedEffect(landmarks) {
        // Clear non-location/non-copyright overlays
        mapView.overlays.removeAll { it is Marker }

        landmarks.forEach { landmark ->
            val marker = Marker(mapView).apply {
                position = GeoPoint(landmark.lat, landmark.lon)
                title = landmark.title
                snippet = "Score: ${landmark.score}"
                icon = createScoreMarkerDrawable(context, landmark.score)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)

                setOnMarkerClickListener { _, _ ->
                    // Selecting a marker ONLY opens details and animates camera (No auto visit)
                    viewModel.selectLandmark(landmark)
                    mapView.controller.animateTo(
                        GeoPoint(landmark.lat, landmark.lon),
                        14.0,
                        1000L
                    )
                    true
                }
            }
            mapView.overlays.add(marker)
        }
        mapView.invalidate()
    }

    val sheetState = rememberModalBottomSheetState()

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize()
        )

        // Quick Selection Carousel for Landmark Markers
        if (landmarks.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(8.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                LazyRow(
                    modifier = Modifier.padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(landmarks, key = { it.id }) { landmark ->
                        val chipColor = when {
                            landmark.score >= 75 -> Color(0xFF2E7D32)
                            landmark.score >= 50 -> Color(0xFFF57C00)
                            else -> Color(0xFFD32F2F)
                        }

                        Surface(
                            color = chipColor,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.clickable {
                                viewModel.selectLandmark(landmark)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Place,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.height(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = landmark.title,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating Action Button to Recenter on User Location
        FloatingActionButton(
            onClick = {
                if (hasLocationPermission) {
                    viewModel.fetchUserLocation()
                    if (userLat != null && userLon != null) {
                        mapView.controller.animateTo(
                            GeoPoint(userLat!!, userLon!!),
                            14.0,
                            1000L
                        )
                    }
                } else {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 24.dp, end = 16.dp),
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ) {
            Icon(Icons.Default.MyLocation, contentDescription = "My Location")
        }

        // Bottom Sheet for Landmark Details & Visit Action
        if (selectedLandmark != null) {
            ModalBottomSheet(
                onDismissRequest = { viewModel.selectLandmark(null) },
                sheetState = sheetState
            ) {
                val landmark = selectedLandmark!!
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        AsyncImage(
                            model = landmark.image,
                            contentDescription = landmark.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            error = painterResource(android.R.drawable.ic_menu_report_image),
                            placeholder = painterResource(android.R.drawable.ic_menu_gallery)
                        )

                        val badgeColor = when {
                            landmark.score >= 75 -> Color(0xFF2E7D32)
                            landmark.score >= 50 -> Color(0xFFF57C00)
                            else -> Color(0xFFD32F2F)
                        }

                        Surface(
                            color = badgeColor,
                            shape = RoundedCornerShape(bottomStart = 8.dp),
                            modifier = Modifier.align(Alignment.TopEnd)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.height(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = String.format(java.util.Locale.US, "Score: %.1f", landmark.score),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = landmark.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Visits: ${landmark.visitCount}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Avg Distance: ${String.format(java.util.Locale.US, "%.2f", landmark.avgDistance)} km",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Coordinates: (${String.format(java.util.Locale.US, "%.4f", landmark.lat)}, ${String.format(java.util.Locale.US, "%.4f", landmark.lon)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = { viewModel.visitSelectedLandmark(landmark) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isVisiting,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        if (isVisiting) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .height(20.dp)
                                    .width(20.dp),
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Processing Visit...")
                        } else {
                            Icon(Icons.Default.DirectionsRun, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Visit Landmark Now")
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

// Generate score-colored pin drawable for OsmDroid
private fun createScoreMarkerDrawable(context: Context, score: Double): Drawable {
    val colorInt = when {
        score >= 75 -> android.graphics.Color.parseColor("#2E7D32") // Green
        score >= 50 -> android.graphics.Color.parseColor("#F57C00") // Orange
        else -> android.graphics.Color.parseColor("#D32F2F")        // Red
    }

    val width = 64
    val height = 80
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorInt
        style = Paint.Style.FILL
    }

    val path = Path().apply {
        moveTo(width / 2f, height.toFloat())
        cubicTo(width * 0.1f, height * 0.6f, 0f, height * 0.4f, 0f, width / 2f)
        arcTo(0f, 0f, width.toFloat(), width.toFloat(), 180f, 180f, false)
        cubicTo(width.toFloat(), height * 0.4f, width * 0.9f, height * 0.6f, width / 2f, height.toFloat())
        close()
    }
    canvas.drawPath(path, paint)

    val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(width / 2f, width / 2f, width / 4f, innerPaint)

    return BitmapDrawable(context.resources, bitmap)
}
