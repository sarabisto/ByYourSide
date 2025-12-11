package com.project.byyourside

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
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
    private val db = FirebaseFirestore.getInstance()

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
        confirmButton.setOnClickListener {
            confirmAndComplete()
        }

        val cancelButton = findViewById<Button>(R.id.cancelButton)
        cancelButton.setOnClickListener {
            setResult(Activity.RESULT_CANCELED)
            finish()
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
                setResult(Activity.RESULT_OK)
                finish()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, getString(R.string.subtask_location_confirmed), Toast.LENGTH_SHORT).show()
                setResult(Activity.RESULT_CANCELED)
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

    override fun onBackPressed() {
        setResult(Activity.RESULT_CANCELED)
        super.onBackPressed()
    }
}