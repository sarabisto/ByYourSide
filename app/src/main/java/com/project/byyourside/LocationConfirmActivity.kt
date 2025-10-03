package com.project.byyourside

import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class LocationConfirmActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var googleMap: GoogleMap
    private lateinit var location: LatLng
    private lateinit var subtaskId: String
    private lateinit var subtaskTitle: String
    private val db = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)


        setContentView(R.layout.activity_location_confirm)

        // Recupera i dati dall'intent
        val latitude = intent.getDoubleExtra("latitude", 0.0)
        val longitude = intent.getDoubleExtra("longitude", 0.0)
        location = LatLng(latitude, longitude)
        subtaskId = intent.getStringExtra("subtaskId") ?: ""
        subtaskTitle = intent.getStringExtra("subtaskTitle") ?: ""

        setupMapFragment()
    }

    // Aggiungi questo metodo alla LocationConfirmActivity

    private fun setupMapFragment() {
        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.map) as? SupportMapFragment

        if (mapFragment == null) {
            // Se il fragment non esiste, crealo
            val newMapFragment = SupportMapFragment.newInstance()
            supportFragmentManager.beginTransaction()
                .replace(R.id.map, newMapFragment)
                .commit()
            newMapFragment.getMapAsync(this)
        } else {
            mapFragment.getMapAsync(this)
        }
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map

        val sydney = LatLng(-34.0, 151.0)
        googleMap.addMarker(
            MarkerOptions()
                .position(sydney)
                .title("qua")
        )
        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(sydney, 12f))

    }

    private fun confirmAndComplete() {
        val updates = hashMapOf<String, Any>(
            "isCompleted" to true,
            "completedLatitude" to location.latitude,
            "completedLongitude" to location.longitude,
            "completedTimestamp" to System.currentTimeMillis(),
            "subEndTime" to FieldValue.serverTimestamp()
        )

        db.collection("subtasks")
            .document(subtaskId)
            .update(updates)
            .addOnSuccessListener {
                Toast.makeText(this, "Sottoattività completata con posizione", Toast.LENGTH_SHORT).show()
                setResult(Activity.RESULT_OK)
                finish()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Errore nel completamento: ${e.message}", Toast.LENGTH_SHORT).show()
                setResult(Activity.RESULT_CANCELED)
                finish()
            }
    }

    override fun onBackPressed() {
        setResult(Activity.RESULT_CANCELED)
        super.onBackPressed()
    }
}