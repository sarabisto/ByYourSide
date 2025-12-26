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

    private var tvDescription: TextView? = null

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

        tvDescription = findViewById(R.id.tvDescription)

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

            // Aggiungi marker per la posizione
            overlays.add(Marker(this).apply {
                position = currentLocation
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = if (isViewOnly) "Posizione salvata" else getString(R.string.current_location_title)
                snippet = "Lat: ${"%.6f".format(currentLocation.latitude)}\nLon: ${"%.6f".format(currentLocation.longitude)}"
            })
        }
    }

    private fun setupConfirmButton() {
        val confirmButton = findViewById<Button>(R.id.confirmButton)
        val cancelButton = findViewById<Button>(R.id.cancelButton)

        if (isViewOnly) {
            // Modalità sola lettura (Caregiver)

            // Usiamo ?. (safe call) per evitare crash se la view non esiste
            tvDescription?.visibility = View.GONE

            // Nascondiamo i bottoni di modifica
            confirmButton.visibility = View.GONE
            cancelButton.visibility = View.GONE

        } else {
            // Modalità Utente (Conferma posizione)
            confirmButton.visibility = View.VISIBLE
            cancelButton.visibility = View.VISIBLE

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
        // Usiamo un Batch per garantire che o tutto viene salvato, o niente
        val batch = db.batch()

        // 1. Aggiorna la task corrente
        val currentRef = db.collection("subtasks").document(subtaskId)
        val updates = hashMapOf<String, Any>(
            "isCompleted" to true,
            "completedLatitude" to currentLocation.latitude,
            "completedLongitude" to currentLocation.longitude,
            "endTime" to com.google.firebase.Timestamp.now()
        )
        batch.update(currentRef, updates)

        // 2. Gestione sblocco task successive (ricevute dall'Adapter)
        val nextGroupIds = intent.getStringArrayListExtra("nextGroupIds")

        if (!nextGroupIds.isNullOrEmpty()) {
            for (nextId in nextGroupIds) {
                val nextRef = db.collection("subtasks").document(nextId)
                // Sblocca impostando startTime
                batch.update(nextRef, "startTime", com.google.firebase.Timestamp.now())
            }
        }

        // 3. Esegui il commit
        batch.commit()
            .addOnSuccessListener {
                Toast.makeText(this, getString(R.string.subtask_location_confirmed), Toast.LENGTH_SHORT).show()
                setResult(RESULT_OK)
                finish()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Errore durante il salvataggio", Toast.LENGTH_SHORT).show()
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