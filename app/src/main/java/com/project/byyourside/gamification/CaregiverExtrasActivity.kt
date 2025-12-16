package com.project.byyourside.gamification

import android.content.SharedPreferences
import android.os.Bundle
import android.view.View
import android.widget.GridView
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import com.project.byyourside.R
import com.squareup.picasso.Picasso

class CaregiverExtrasActivity : AppCompatActivity() {

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private val storage by lazy { FirebaseStorage.getInstance().reference.child("profileImages") }

    private lateinit var grid: GridView
    private lateinit var progress: ProgressBar

    private lateinit var sharedPreferences: SharedPreferences
    private val PREFS_NAME = "UserProgress"

    // Le chiavi per Firestore
    private val iconKeys = listOf(
        "caregiver_icon1","caregiver_icon2","caregiver_icon3",
        "caregiver_icon4","caregiver_icon5","caregiver_icon6",
        "caregiver_icon7","caregiver_icon8","caregiver_icon9"
    )

    private val iconImages = listOf(
        R.drawable.caregiver_icon1, R.drawable.caregiver_icon2, R.drawable.caregiver_icon3,
        R.drawable.caregiver_icon4, R.drawable.caregiver_icon5, R.drawable.caregiver_icon6,
        R.drawable.caregiver_icon7, R.drawable.caregiver_icon8, R.drawable.caregiver_icon9
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_caregiver_extras)

        grid = findViewById(R.id.gridIcons)
        progress = findViewById(R.id.progress)

        // Inizializza SharedPreferences
        sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        // Safety check
        val email = auth.currentUser?.email ?: run { finish(); return }
        db.collection("users").whereEqualTo("email", email).limit(1).get()
            .addOnSuccessListener { qs ->
                val type = qs.documents.firstOrNull()?.getString("userType") ?: ""
                if (type == "User") { finish(); return@addOnSuccessListener }
                loadIcons()
            }
            .addOnFailureListener { finish() }
    }

    private fun loadIcons() {
        progress.visibility = View.VISIBLE
        val urls = mutableListOf<Pair<String, String>>()

        fun fetchForExt(idx: Int, ext: String, onDone: () -> Unit) {
            val key = iconKeys[idx]
            storage.child("$key.$ext").downloadUrl
                .addOnSuccessListener { uri ->
                    urls.add(key to uri.toString())
                    onDone()
                }
                .addOnFailureListener { onDone() }
        }

        var completed = 0
        val total = iconKeys.size
        repeat(total) { i ->
            fetchForExt(i, "png") {
                if (!urls.any { it.first == iconKeys[i] }) {
                    fetchForExt(i, "jpg") {
                        completed++
                        if (completed == total) onAllFetched(urls)
                    }
                } else {
                    completed++
                    if (completed == total) onAllFetched(urls)
                }
            }
        }
    }

    private fun onAllFetched(urls: List<Pair<String, String>>) {
        progress.visibility = View.GONE

        // Ordina in base all'ordine definito in iconKeys per mantenere la corrispondenza con iconImages
        val sorted = iconKeys.mapNotNull { key -> urls.find { it.first == key } }
        val adapter = CaregiverIconsAdapter(this, sorted.map { it.second })
        grid.adapter = adapter

        // Gestione del Click allineata a GamificationActivity
        grid.setOnItemClickListener { _, _, position, _ ->
            // Recupera la chiave stringa per Firestore
            val key = iconKeys[position]

            // Recupera l'ID numerico locale per SharedPreferences (usando la posizione)
            // Usa un fallback nel caso la lista non sia allineata
            val localResId = iconImages.getOrElse(position) { R.drawable.person_circle }

            val email = auth.currentUser?.email ?: return@setOnItemClickListener

            db.collection("users").whereEqualTo("email", email).limit(1).get()
                .addOnSuccessListener { qs ->
                    val doc = qs.documents.firstOrNull() ?: return@addOnSuccessListener

                    // 1. Salva su Firestore (Chiave Stringa)
                    doc.reference.set(mapOf("profileImageKey" to key), SetOptions.merge())
                        .addOnSuccessListener {

                            // 2. Salva su SharedPreferences (ID Numerico) come in Gamification
                            sharedPreferences.edit {
                                putInt("selectedProfileImage", localResId)
                            }

                            Toast.makeText(this, getString(R.string.saving_ok), Toast.LENGTH_SHORT).show()
                        }
                        .addOnFailureListener {
                            Toast.makeText(this, getString(R.string.saving_error), Toast.LENGTH_SHORT).show()
                        }
                }
        }
    }

    class CaregiverIconsAdapter(
        private val act: CaregiverExtrasActivity,
        private val urls: List<String>
    ) : android.widget.BaseAdapter() {
        override fun getCount() = urls.size
        override fun getItem(position: Int) = urls[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup?): View {
            val iv = convertView as? android.widget.ImageView ?: android.widget.ImageView(act).apply {
                layoutParams = android.widget.AbsListView.LayoutParams(220, 220)
                scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                setPadding(8,8,8,8) // Un po' di padding estetico
            }
            Picasso.get().load(urls[position]).placeholder(R.drawable.person_circle).into(iv)
            return iv
        }
    }
}