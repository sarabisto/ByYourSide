package com.project.byyourside.gamification

import android.content.SharedPreferences
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.project.byyourside.R

class CaregiverExtrasActivity : AppCompatActivity() {

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }

    // Non serve più FirebaseStorage perché usiamo le risorse locali
    // private val storage ... RIMOSSO

    private lateinit var grid: GridView
    private lateinit var progress: ProgressBar // La progress bar ora è quasi inutile, ma la lasciamo per coerenza
    private lateinit var adapter: CaregiverIconsAdapter

    private lateinit var sharedPreferences: SharedPreferences
    private val prefsName = "UserProgress"

    // 1. LISTA DELLE CHIAVI (Stringhe da salvare nel DB)
    private val iconKeys = listOf(
        "caregiver_icon1", "caregiver_icon2", "caregiver_icon3",
        "caregiver_icon4", "caregiver_icon5", "caregiver_icon6",
        "caregiver_icon7", "caregiver_icon8", "caregiver_icon9"
    )

    // 2. LISTA DELLE RISORSE LOCALI (Immagini da mostrare subito)
    // Assicurati di avere questi file nella cartella res/drawable!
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

        // Nascondiamo la progress bar perché le immagini locali sono istantanee
        progress.visibility = View.GONE

        sharedPreferences = getSharedPreferences(prefsName, MODE_PRIVATE)

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        // Impostiamo l'adapter con le immagini locali
        adapter = CaregiverIconsAdapter(this, iconImages)
        grid.adapter = adapter

        // Setup del click
        setupGridClick()
    }

    private fun setupGridClick() {
        grid.setOnItemClickListener { _, _, position, _ ->

            // Recupera la chiave corrispondente alla posizione cliccata
            val key = iconKeys.getOrElse(position) { "caregiver_icon1" }
            val email = auth.currentUser?.email ?: return@setOnItemClickListener

            // Salvataggio su Firestore (identico a prima)
            db.collection("users").whereEqualTo("email", email).limit(1).get()
                .addOnSuccessListener { qs ->
                    val doc = qs.documents.firstOrNull() ?: return@addOnSuccessListener

                    doc.reference.set(mapOf("profileImageKey" to key), SetOptions.merge())
                        .addOnSuccessListener {
                            // Salvataggio locale nelle preferenze
                            sharedPreferences.edit { putString("selectedProfileImageKey", key) }
                            Toast.makeText(this, getString(R.string.saving_ok), Toast.LENGTH_SHORT).show()
                        }
                        .addOnFailureListener {
                            Toast.makeText(this, getString(R.string.saving_error), Toast.LENGTH_SHORT).show()
                        }
                }
        }
    }

    // Adapter semplificato per risorse locali (niente Picasso)
    class CaregiverIconsAdapter(
        private val context: android.content.Context,
        private val images: List<Int> // Riceve ID risorse (Int) invece di URL (String)
    ) : BaseAdapter() {

        override fun getCount() = images.size
        override fun getItem(position: Int) = images[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val iv = convertView as? ImageView ?: ImageView(context).apply {
                layoutParams = android.widget.AbsListView.LayoutParams(220, 220)
                scaleType = ImageView.ScaleType.CENTER_CROP
                setPadding(8, 8, 8, 8)
            }

            // Caricamento istantaneo da risorsa locale
            iv.setImageResource(images[position])

            return iv
        }
    }
}