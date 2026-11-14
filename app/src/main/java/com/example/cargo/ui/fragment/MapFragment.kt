package com.example.cargo.ui.fragment

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.preference.PreferenceManager
import com.example.cargo.R
import com.example.cargo.databinding.FragmentMapBinding
import com.example.cargo.ui.Model.Spot
import com.example.cargo.ui.Model.Tier
import com.example.cargo.ui.cloud.ServerRepository
import com.example.cargo.ui.data.AuthRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.infowindow.InfoWindow
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import kotlin.time.Duration.Companion.milliseconds
import androidx.core.graphics.toColorInt

class MapFragment : Fragment() {

    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!

    private val serverRepository = ServerRepository()

    /** The player's live position on the map (follows the GPS like Pokemon GO). */
    private var locationOverlay: MyLocationNewOverlay? = null

    /** Spot markers currently on the map, so they can be replaced on refresh. */
    private val spotMarkers = mutableListOf<Marker>()

    private var firstFixDone = false
    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) setupPlayerLocation() else refreshSpots()
        }

    private val esriStreet = object : OnlineTileSourceBase(
        "EsriStreet", 0, 19, 256, "",
        arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/")
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String =
            baseUrl +
                    MapTileIndex.getZoom(pMapTileIndex) + "/" +
                    MapTileIndex.getY(pMapTileIndex) + "/" +
                    MapTileIndex.getX(pMapTileIndex)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext().applicationContext
        val config = Configuration.getInstance()
        config.load(ctx, PreferenceManager.getDefaultSharedPreferences(ctx))
        config.userAgentValue = "${ctx.packageName}/1.0"

        // Fresh cache folder so old cached error/watermark tiles are ignored
        config.osmdroidBasePath = java.io.File(ctx.filesDir, "osmdroid_esri")
        config.osmdroidTileCache = java.io.File(ctx.filesDir, "osmdroid_esri/tiles")

        _binding = FragmentMapBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val map = binding.mapView
        map.setTileSource(esriStreet)
        map.setMultiTouchControls(true)
        map.isHorizontalMapRepetitionEnabled = false
        map.isVerticalMapRepetitionEnabled = false
        map.setScrollableAreaLimitLatitude(85.0, -85.0, 0)
        map.minZoomLevel = 3.0
        map.maxZoomLevel = 19.0
        map.controller.setZoom(5.0)

        // Tap on empty map closes any open info window
        map.overlays.add(MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                InfoWindow.closeAllInfoWindowsOn(map)
                return false
            }
            override fun longPressHelper(p: GeoPoint?) = false
        }))

        if (hasLocationPermission()) {
            setupPlayerLocation()
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }

        // Reload the spots every 30 s
        //While the activity is open
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    refreshSpots()
                    delay(REFRESH_MS.milliseconds)
                }
            }
        }
    }

    private fun hasLocationPermission(): Boolean {
        val ctx = requireContext()
        return ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
    }

    /** Shows the player on the map and keeps the camera following them. */
    private fun setupPlayerLocation() {
        if (locationOverlay != null || _binding == null) return
        val map = binding.mapView

        val overlay = MyLocationNewOverlay(GpsMyLocationProvider(requireContext()), map).apply {
            enableMyLocation()
            enableFollowLocation()
            isOptionsMenuEnabled = false
            runOnFirstFix {
                activity?.runOnUiThread {
                    if (_binding == null) return@runOnUiThread
                    firstFixDone = true
                    map.controller.setZoom(PLAYER_ZOOM)
                    myLocation?.let { map.controller.setCenter(it) }
                    refreshSpots()
                }
            }
        }
        locationOverlay = overlay
        map.overlays.add(overlay)
    }

    /** Loads spots from the server and shows the ones within RADIUS_METERS of the player. */
    private fun refreshSpots() {
        viewLifecycleOwner.lifecycleScope.launch {
            // The spot's author_name is the player's username (Firebase displayName is never set)
            val me = context?.let { AuthRepository(it).getCurrentUser()?.username }
            var loadFailed = false
            val allSpots = try {
                serverRepository.getAllSpots(excludeAuthor = me)
            } catch (e: Exception) {
                Log.e("MapFragment", "Could not load spots", e)
                loadFailed = true
                emptyList()
            }

            if (_binding == null) return@launch
            val map = binding.mapView
            val player = locationOverlay?.myLocation

            val spots: List<Spot> = if (player != null) {
                allSpots.mapNotNull { spot ->
                    val result = FloatArray(1)
                    Location.distanceBetween(
                        player.latitude, player.longitude, spot.lat, spot.lng, result
                    )
                    if (result[0] <= RADIUS_METERS) spot.copy(distanceMeters = result[0]) else null
                }.sortedBy { it.distanceMeters }
            } else {
                allSpots
            }

            // Replace the old markers
            map.overlays.removeAll(spotMarkers)
            spotMarkers.clear()

            spots.forEach { spot ->
                val marker = Marker(map).apply {
                    position = GeoPoint(spot.lat, spot.lng)
                    title = spot.car_name
                    snippet = "${spot.rarity.name} • ${spot.author_name}"
                    icon = tintedIcon(spot.rarity)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    infoWindow = SpotInfoWindow(map, spot)
                }
                spotMarkers.add(marker)
                map.overlays.add(marker)
            }

            // Keep the player's icon above the spots
            locationOverlay?.let {
                map.overlays.remove(it)
                map.overlays.add(it)
            }

            if (spots.isEmpty()) {
                binding.emptyText.text = when {
                    loadFailed -> "Could not load spots"
                    player != null -> "No spots within 30 km"
                    else -> "No spots yet."
                }
                binding.emptyText.visibility = View.VISIBLE
            } else {
                binding.emptyText.visibility = View.GONE
            }

            // Without a GPS position (permission denied), just show all spots
            if (player == null && !firstFixDone && locationOverlay == null) {
                if (spots.size == 1) {
                    map.controller.setZoom(15.0)
                    map.controller.setCenter(GeoPoint(spots[0].lat, spots[0].lng))
                } else if (spots.size > 1) {
                    val points = spots.map { GeoPoint(it.lat, it.lng) }
                    map.post { map.zoomToBoundingBox(BoundingBox.fromGeoPoints(points), true, 120) }
                }
            }
            map.invalidate()
        }
    }

    /** Pin icon coloured by tier. */
    private fun tintedIcon(tier: Tier) =
        DrawableCompat.wrap(ContextCompat.getDrawable(requireContext(), R.drawable.ic_map)!!.mutate())
            .also { DrawableCompat.setTint(it, colorFor(tier)) }

    private fun colorFor(tier: Tier): Int = when (tier) {
        Tier.COMMON -> "#2196F3".toColorInt()
        Tier.UNCOMMON -> "#4CAF50".toColorInt()
        Tier.RARE -> "#1565C0".toColorInt()
        Tier.EPIC -> "#9C27B0".toColorInt()
        Tier.LEGENDARY -> "#FF9800".toColorInt()
    }

    /** Popup with the photo, shown when a pin is tapped. */
    private class SpotInfoWindow(mapView: org.osmdroid.views.MapView, private val spot: Spot) :
        InfoWindow(R.layout.info_window_spot, mapView) {

        override fun onOpen(item: Any?) {
            mView.findViewById<TextView>(R.id.spotTitle).text = spot.car_name
            mView.findViewById<TextView>(R.id.spotSnippet).text =
                "${spot.rarity.name} • ${spot.author_name}"

            val photo = mView.findViewById<ImageView>(R.id.spotPhoto)
            val bitmap = spot.toBitmap()
            if (bitmap != null) {
                photo.setImageBitmap(bitmap)
                photo.visibility = View.VISIBLE
            } else {
                photo.visibility = View.GONE
            }
            mView.setOnClickListener { close() }
        }

        override fun onClose() {}
    }

    override fun onResume() {
        super.onResume()
        binding.mapView.onResume()
        locationOverlay?.apply {
            enableMyLocation()
            enableFollowLocation()
        }
    }

    override fun onPause() {
        super.onPause()
        locationOverlay?.disableMyLocation()
        binding.mapView.onPause()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        locationOverlay?.disableMyLocation()
        locationOverlay = null
        spotMarkers.clear()
        firstFixDone = false
        _binding = null
    }

    companion object {
        private const val RADIUS_METERS = 30_000f
        private const val PLAYER_ZOOM = 17.0
        private const val REFRESH_MS = 30_000L

        fun newInstance() = MapFragment()
    }
}