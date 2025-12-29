package com.project.byyourside.gamification

import android.content.SharedPreferences
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.project.byyourside.R

/**
 * Activity che permette ai Caregiver di personalizzare il proprio profilo selezionando un avatar.
 *
 * **Funzionamento:**
 * 1. Mostra una griglia di immagini predefinite salvate nell'app.
 * 2. Quando l'utente clicca su un'icona, viene recuperata la "chiave" stringa corrispondente (es. "caregiver_icon1").
 * 3. Questa chiave viene salvata su **Firestore** nel documento dell'utente (campo `profileImageKey`).
 * 4. Viene aggiornata anche la **SharedPreferences** locale per un aggiornamento immediato della UI in altre schermate.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class CaregiverExtrasActivity : AppCompatActivity() {

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private lateinit var grid: GridView
    private lateinit var adapter: CaregiverIconsAdapter

    private lateinit var sharedPreferences: SharedPreferences
    private val prefsName = "UserProgress"

    // LISTA DELLE CHIAVI
    private val iconKeys = listOf(
        "caregiver_icon1", "caregiver_icon2", "caregiver_icon3",
        "caregiver_icon4", "caregiver_icon5", "caregiver_icon6",
        "caregiver_icon7", "caregiver_icon8", "caregiver_icon9"
    )

    // LISTA DELLE RISORSE LOCALI
    private val iconImages = listOf(
        R.drawable.caregiver_icon1, R.drawable.caregiver_icon2, R.drawable.caregiver_icon3,
        R.drawable.caregiver_icon4, R.drawable.caregiver_icon5, R.drawable.caregiver_icon6,
        R.drawable.caregiver_icon7, R.drawable.caregiver_icon8, R.drawable.caregiver_icon9
    )

    /**
     * Inizializza la UI,
     * configura l'adapter della griglia e i listener per i click.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_caregiver_extras)

        grid = findViewById(R.id.gridIcons)

        sharedPreferences = getSharedPreferences(prefsName, MODE_PRIVATE)

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        // Impostiamo l'adapter con le immagini locali
        adapter = CaregiverIconsAdapter(this, iconImages)
        grid.adapter = adapter

        // Setup del click
        setupGridClick()
    }

    /**
     * Configura il listener per la selezione di un'icona dalla griglia.
     *
     * Al click su un elemento:
     * 1. Determina la chiave stringa (`caregiver_iconX`) basata sulla posizione.
     * 2. Esegue una query Firestore per trovare il documento dell'utente corrente.
     * 3. Aggiorna il campo `profileImageKey` su Firestore.
     * 4. Aggiorna le `SharedPreferences` locali per riflettere il cambiamento immediatamente nella UI.
     */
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

    /**
     * Adapter personalizzato per visualizzare le icone locali in una [GridView].
     * Non utilizza layout XML per le celle, ma crea le [ImageView] programmaticamente per semplicità.
     *
     * @param context Il contesto dell'app.
     * @param images La lista degli ID risorsa (Int) delle immagini.
     */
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