package com.project.byyourside

import android.content.SharedPreferences
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

class GamificationActivity : AppCompatActivity() {

    private lateinit var badgeImage: ImageView
    private lateinit var badgeProgressText: TextView
    private lateinit var profileDaysText: TextView
    private lateinit var unlockedIconsGrid: GridView
    private lateinit var sharedPreferences: SharedPreferences

    private val badgeThreshold = 50
    private val profileThreshold = 15

    // Drawable locali disponibili
    private val iconImages = listOf(
        R.drawable.user_icon1,
        R.drawable.user_icon2,
        R.drawable.user_icon3,
        R.drawable.user_icon4,
        R.drawable.user_icon5,
        R.drawable.user_icon6,
        R.drawable.user_icon7,
        R.drawable.user_icon8,
        R.drawable.user_icon9,
    )

    // Chiavi stabili da salvare in Firestore
    private val iconKeys = listOf(
        "user_icon1","user_icon2","user_icon3",
        "user_icon4","user_icon5","user_icon6",
        "user_icon7","user_icon8","user_icon9"
    )

    // Firebase
    private val db by lazy { FirebaseFirestore.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_gamification)

        sharedPreferences = getSharedPreferences("UserProgress", MODE_PRIVATE)

        badgeImage = findViewById(R.id.badgeImage)
        badgeProgressText = findViewById(R.id.badgeProgressText)
        profileDaysText = findViewById(R.id.profileDaysText)
        unlockedIconsGrid = findViewById(R.id.unlockedIconsGrid)

        // Valori reali salvati
        val completed = sharedPreferences.getInt("completedActivities", 0)
        val days = sharedPreferences.getInt("consecutiveDays", 0)

        // Badge
        val badgeLevel = completed / badgeThreshold
        val nextBadgeGoal = (badgeLevel + 1) * badgeThreshold
        badgeProgressText.text = getString(R.string.progressBarBadge, completed, nextBadgeGoal)
        badgeImage.setImageResource(getBadgeImage(badgeLevel))

        // Sblocco icone profilo in base ai giorni reali
        profileDaysText.text = getString(R.string.progressBarDays, days, profileThreshold)
        // Esempi: 0–14 -> nessuna; 15–29 -> 1 icona; 30–44 -> 2 icone; ...
        val unlockedCount = (days / profileThreshold) - 1

        val iconsToShow = iconImages.mapIndexed { index, resId ->
            if (index <= unlockedCount) resId else R.drawable.lock_svgrepo_com
        }

        unlockedIconsGrid.adapter = ImageAdapter(this, iconsToShow)
        unlockedIconsGrid.setOnItemClickListener { _, _, position, _ ->
            if (position <= unlockedCount) {
                // Salvo localmente la scelta
                sharedPreferences.edit()
                    .putInt("selectedProfileImage", iconImages[position])
                    .apply()

                // Salvo la chiave dell'icona nel documento UTENTE esistente (trovato per email)
                val currentEmail = auth.currentUser?.email
                if (currentEmail != null) {
                    db.collection("users")
                        .whereEqualTo("email", currentEmail)
                        .limit(1)
                        .get()
                        .addOnSuccessListener { qs ->
                            val doc = qs.documents.firstOrNull()
                            if (doc != null) {
                                doc.reference
                                    .set(mapOf("profileImageKey" to iconKeys[position]), SetOptions.merge())
                                    .addOnSuccessListener {
                                        Toast.makeText(this, "Icona del profilo aggiornata!", Toast.LENGTH_SHORT).show()
                                    }
                                    .addOnFailureListener {
                                        Toast.makeText(this, "Errore aggiornando il profilo.", Toast.LENGTH_SHORT).show()
                                    }
                            } else {
                                Toast.makeText(this, "Utente non trovato in Firestore.", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .addOnFailureListener {
                            Toast.makeText(this, "Errore cercando l'utente.", Toast.LENGTH_SHORT).show()
                        }
                } else {
                    Toast.makeText(this, "Utente non autenticato.", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(this, "Icona ancora bloccata!", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<ImageButton>(R.id.btnBackGamification).setOnClickListener { finish() }

        // --- SOLO PER DEBUG UNA TANTUM: chiama e poi commenta ---
        // resetUserProgress(clearProfileKey = true)
    }

    private fun getBadgeImage(level: Int): Int {
        return when (level) {
            0 -> R.drawable.badge1
            1 -> R.drawable.badge2
            2 -> R.drawable.badge3
            else -> R.drawable.badge_max
        }
    }

    /**
     * DEBUG/RESET: azzera i progressi locali e (opzionale) rimuove l'icona profilo dal DB.
     * Chiama una volta, verifica, poi commenta o rimuovi la chiamata in onCreate.
     */
    private fun resetUserProgress(clearProfileKey: Boolean = false) {
        // 1) azzera progressi locali
        sharedPreferences.edit()
            .putInt("completedActivities", 0)
            .putInt("consecutiveDays", 0)
            .remove("selectedProfileImage")
            .apply()
        Toast.makeText(this, "Progressi locali azzerati", Toast.LENGTH_SHORT).show()

        // 2) opzionale: rimuovi il campo profileImageKey su Firestore
        if (clearProfileKey) {
            val currentEmail = auth.currentUser?.email
            if (currentEmail != null) {
                db.collection("users")
                    .whereEqualTo("email", currentEmail)
                    .limit(1)
                    .get()
                    .addOnSuccessListener { qs ->
                        val doc = qs.documents.firstOrNull()
                        doc?.reference?.update("profileImageKey", FieldValue.delete())
                            ?.addOnSuccessListener {
                                Toast.makeText(this, "Icona profilo rimossa dal DB", Toast.LENGTH_SHORT).show()
                            }
                    }
            }
        }
    }

    class ImageAdapter(
        private val context: GamificationActivity,
        private val images: List<Int>
    ) : BaseAdapter() {
        override fun getCount() = images.size
        override fun getItem(position: Int) = images[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: android.view.View?, parent: android.view.ViewGroup?): android.view.View {
            val imageView = ImageView(context)
            imageView.setImageResource(images[position])
            imageView.layoutParams = AbsListView.LayoutParams(200, 200)
            imageView.scaleType = ImageView.ScaleType.CENTER_CROP
            return imageView
        }
    }
}