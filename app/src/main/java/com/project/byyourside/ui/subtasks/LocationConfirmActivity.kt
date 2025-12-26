package com.project.byyourside.ui.subtasks

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.FirebaseFirestore
import com.project.byyourside.R
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

class LocationConfirmActivity : AppCompatActivity() {

    private lateinit var mapView: MapView
    private lateinit var currentLocation: GeoPoint
    private lateinit var subtaskId: String
    private lateinit var subtaskTitle: String
    private lateinit var textViewTvDescription: TextView
    private val db = FirebaseFirestore.getInstance()
    private var isViewOnly: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_location_confirm)

        // Configura OSMDroid
        Configuration.getInstance().apply {
            load(this@LocationConfirmActivity, getSharedPreferences("osmdroid", MODE_PRIVATE))
            userAgentValue = packageName
        }

        // Recupera i dati dall'intent
        val latitude = intent.getDoubleExtra("latitude", 0.0)
        val longitude = intent.getDoubleExtra("longitude", 0.0)
        currentLocation = GeoPoint(latitude, longitude)
        subtaskId = intent.getStringExtra("subtaskId") ?: ""
        subtaskTitle = intent.getStringExtra("subtaskTitle") ?: ""

        isViewOnly = intent.getBooleanExtra("viewOnly", false)

        setupMap()
        setupConfirmButton()
    }

    private fun setupMap() {
        mapView = findViewById<MapView>(R.id.mapView).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)

            controller.apply {
                setZoom(15.0)
                setCenter(currentLocation)
            }

            // Aggiungi marker per la posizione corrente
            overlays.add(Marker(this).apply {
                position = currentLocation
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = getString(R.string.current_location_title)
                snippet = "Lat: ${"%.6f".format(currentLocation.latitude)}\nLon: ${"%.6f".format(currentLocation.longitude)}"
            })
        }
    }

    private fun setupConfirmButton() {
        val confirmButton = findViewById<Button>(R.id.confirmButton)
        val cancelButton = findViewById<Button>(R.id.cancelButton)

        if(isViewOnly){
            textViewTvDescription = findViewById(R.id.tvDescription)
            textViewTvDescription.visibility = View.GONE
            confirmButton.visibility = View.GONE
            cancelButton.visibility = View.GONE

        }else{
            confirmButton.setOnClickListener {
                confirmAndComplete()
            }

            cancelButton.setOnClickListener {
                setResult(RESULT_CANCELED)
                finish()
            }
        }
    }

    private fun confirmAndComplete() {
        val updates = mapOf(
            "isCompleted" to true,
            "completedLatitude" to currentLocation.latitude,
            "completedLongitude" to currentLocation.longitude,
            "endTime" to com.google.firebase.Timestamp.now()
        )

        db.collection("subtasks")
            .document(subtaskId)
            .update(updates)
            .addOnSuccessListener {
                Toast.makeText(this, getString(R.string.subtask_location_confirmed), Toast.LENGTH_SHORT).show()
                setResult(RESULT_OK)
                finish()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, getString(R.string.subtask_location_confirmed), Toast.LENGTH_SHORT).show()
                setResult(RESULT_CANCELED)
                finish()
            }
    }

    override fun onResume() {
        super.onResume()
        mapView.onResume()
    }

    override fun onPause() {
        super.onPause()
        mapView.onPause()
    }

}