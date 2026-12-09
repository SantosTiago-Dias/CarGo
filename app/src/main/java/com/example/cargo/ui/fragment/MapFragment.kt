package com.example.cargo.ui.fragment

import com.example.cargo.ui.Model.label
import android.Manifest
import android.annotation.SuppressLint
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
import com.google.android.gms.location.LocationServices
import com.google.firebase.auth.FirebaseAuth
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
import org.osmdroid.views.overlay.mylocation.IMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import kotlin.time.Duration.Companion.milliseconds
import androidx.core.graphics.toColorInt
import kotlin.math.cos

class MapFragment : Fragment() {

    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!

    private val serverRepository = ServerRepository()

    /** The player's live position on the map (follows the GPS like Pokemon GO). */
    private var locationOverlay: MyLocationNewOverlay? = null

    /** Spot markers currently on the map, so they can be replaced on refresh. */
    private val spotMarkers = mutableListOf<Marker>()

    private var firstFixDone = false

    /** Last known player position, used before/without a live GPS fix. */
    private var lastCenter: GeoPoint? = null
    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) setupPlayerLocation() else showLocationRequired()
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
        // Only the 30 km around the player is ever shown: start at street level and
        // keep the map hidden until we know where the player is, so world tiles never load.
        map.minZoomLevel = MIN_ZOOM
        map.maxZoomLevel = 19.0
        map.controller.setZoom(PLAYER_ZOOM)
        map.visibility = View.INVISIBLE
        binding.loadingOverlay.visibility = View.VISIBLE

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

    /** Without location there is no 30 km area to show. */
    private fun showLocationRequired() {
        if (_binding == null) return
        binding.mapView.visibility = View.INVISIBLE
        binding.loadingOverlay.visibility = View.GONE
        binding.emptyText.text = "Ativa a localização para ver o mapa"
        binding.emptyText.visibility = View.VISIBLE
    }

    /** Shows the player on the map and keeps the camera following them. */
    @SuppressLint("MissingPermission") // only called after the permission check
    private fun setupPlayerLocation() {
        if (locationOverlay != null || _binding == null) return
        val map = binding.mapView

        // Last known position opens the map right away, before the GPS gets a fresh fix
        LocationServices.getFusedLocationProviderClient(requireContext()).lastLocation
            .addOnSuccessListener { last ->
                if (last != null && !firstFixDone) showAreaAround(GeoPoint(last.latitude, last.longitude))
            }

        val overlay = object : MyLocationNewOverlay(GpsMyLocationProvider(requireContext()), map) {
            override fun onLocationChanged(location: Location?, source: IMyLocationProvider?) {
                super.onLocationChanged(location, source)
                // The allowed area moves with the player
                location?.let { loc -> map.post { limitAreaTo(GeoPoint(loc.latitude, loc.longitude)) } }
            }
        }.apply {
            enableMyLocation()
            enableFollowLocation()
            isOptionsMenuEnabled = false
            runOnFirstFix {
                activity?.runOnUiThread {
                    if (_binding == null) return@runOnUiThread
                    firstFixDone = true
                    myLocation?.let { showAreaAround(it) }
                }
            }
        }
        locationOverlay = overlay
        map.overlays.add(overlay)
    }

    /** Centres the map on [center] at street level, reveals it and loads the nearby spots. */
    private fun showAreaAround(center: GeoPoint) {
        if (_binding == null) return
        val map = binding.mapView
        limitAreaTo(center)
        map.controller.setZoom(PLAYER_ZOOM)
        map.controller.setCenter(center)
        if (map.visibility != View.VISIBLE) {
            map.visibility = View.VISIBLE
            binding.emptyText.visibility = View.GONE
            hideLoading()
        }
        refreshSpots()
    }

    /** Fades the loading screen out, leaving a moment for the first tiles to draw. */
    private fun hideLoading() {
        val overlay = binding.loadingOverlay
        if (overlay.visibility != View.VISIBLE) return
        overlay.animate()
            .alpha(0f)
            .setStartDelay(LOADING_FADE_DELAY_MS)
            .setDuration(LOADING_FADE_MS)
            .withEndAction {
                overlay.visibility = View.GONE
                overlay.alpha = 1f
            }
    }

    /** Panning is limited to a box of RADIUS_METERS around [center]. */
    private fun limitAreaTo(center: GeoPoint) {
        if (_binding == null) return
        lastCenter = center
        val dLat = RADIUS_METERS / 111_320.0
        val dLon = RADIUS_METERS / (111_320.0 * cos(Math.toRadians(center.latitude)).coerceAtLeast(0.01))
        binding.mapView.setScrollableAreaLimitDouble(
            BoundingBox(center.latitude + dLat, center.longitude + dLon, center.latitude - dLat, center.longitude - dLon)
        )
    }

    /** Loads spots from the server and shows the ones within RADIUS_METERS of the player. */
    private fun refreshSpots() {
        viewLifecycleOwner.lifecycleScope.launch {
            // Own spots are hidden by uid; the username only matters for old spots without one
            val myUid = FirebaseAuth.getInstance().currentUser?.uid
            val myName = context?.let { AuthRepository(it).getCurrentUser()?.username }
            var loadFailed = false
            val allSpots = try {
                serverRepository.getAllSpots(myUid = myUid, myName = myName)
            } catch (e: Exception) {
                Log.e("MapFragment", "Could not load spots", e)
                loadFailed = true
                emptyList()
            }

            if (_binding == null) return@launch
            val map = binding.mapView
            // No position yet -> nothing to show (the map is still hidden)
            val player = locationOverlay?.myLocation ?: lastCenter ?: return@launch

            val spots: List<Spot> = allSpots.mapNotNull { spot ->
                val result = FloatArray(1)
                Location.distanceBetween(
                    player.latitude, player.longitude, spot.lat, spot.lng, result
                )
                if (result[0] <= RADIUS_METERS) spot.copy(distanceMeters = result[0]) else null
            }.sortedBy { it.distanceMeters }

            // Replace the old markers
            map.overlays.removeAll(spotMarkers)
            spotMarkers.clear()

            spots.forEach { spot ->
                val marker = Marker(map).apply {
                    position = GeoPoint(spot.lat, spot.lng)
                    title = spot.car_name
                    snippet = "${spot.rarity.label} • ${spot.author_name}"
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
                binding.emptyText.text =
                    if (loadFailed) "Não foi possível carregar os avistamentos" else "Sem avistamentos num raio de 30 km"
                binding.emptyText.visibility = View.VISIBLE
            } else {
                binding.emptyText.visibility = View.GONE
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
                "${spot.rarity.label} • ${spot.author_name}"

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
        binding.loadingOverlay.animate().cancel()
        locationOverlay?.disableMyLocation()
        locationOverlay = null
        spotMarkers.clear()
        firstFixDone = false
        lastCenter = null
        _binding = null
    }

    companion object {
        private const val RADIUS_METERS = 30_000f
        private const val PLAYER_ZOOM = 15.0

        // Zoom 11 shows ~60 km across a phone screen, i.e. the whole 30 km radius and no more
        private const val MIN_ZOOM = 11.0
        private const val REFRESH_MS = 30_000L
        private const val LOADING_FADE_DELAY_MS = 400L
        private const val LOADING_FADE_MS = 300L

        fun newInstance() = MapFragment()
    }
}