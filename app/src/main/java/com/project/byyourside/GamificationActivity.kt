package com.project.byyourside
import IconsAdapter
import android.content.SharedPreferences
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

class GamificationActivity : AppCompatActivity() {

    // UI Components
    private lateinit var badgeImage: ImageView
    private lateinit var badgeProgressText: TextView
    private lateinit var profileDaysText: TextView
    private lateinit var unlockedIconsGrid: RecyclerView // Ora è una RecyclerView
    private lateinit var btnBack: ImageButton

    // SharedPreferences
    private lateinit var sharedPreferences: SharedPreferences
    private val PREFS_NAME = "UserProgress"

    // Chiavi SharedPreferences (Solo lettura per i contatori)
    private val KEY_COMPLETED_ACTIVITIES = "completedActivities"
    private val KEY_DAY_COUNT = "day_count"

    // --- LOGICA LIVELLI ---
    private val badgeThreshold = 50

    // Soglie per sbloccare le icone (Giorni richiesti)
    private val unlockThresholds = listOf(
        1, 3, 7, 10, 14, 21, 30, 45, 60, 90, 120, 150, 200, 365
    )

    // Risorse Immagini
    private val iconImages = listOf(
        R.drawable.user_icon1, R.drawable.user_icon2, R.drawable.user_icon3,
        R.drawable.user_icon4, R.drawable.user_icon5, R.drawable.user_icon6,
        R.drawable.user_icon7, R.drawable.user_icon8, R.drawable.user_icon9,
        R.drawable.user_icon10, R.drawable.user_icon11, R.drawable.user_icon12,
        R.drawable.user_icon13, R.drawable.user_icon14, R.drawable.user_icon15
    )

    // Chiavi Firestore per salvare la selezione dell'icona
    private val iconKeys = listOf(
        "user_icon1", "user_icon2", "user_icon3", "user_icon4", "user_icon5",
        "user_icon6", "user_icon7", "user_icon8", "user_icon9", "user_icon10",
        "user_icon11", "user_icon12", "user_icon13", "user_icon14", "user_icon15"
    )

    private val db by lazy { FirebaseFirestore.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_gamification)

        // Init UI
        badgeImage = findViewById(R.id.badgeImage)
        badgeProgressText = findViewById(R.id.badgeProgressText)
        profileDaysText = findViewById(R.id.profileDaysText)
        unlockedIconsGrid = findViewById(R.id.unlockedIconsGrid)
        btnBack = findViewById(R.id.btnBackGamification)

        // CONFIGURAZIONE RECYCLER VIEW
        // Imposta una griglia a 3 colonne
        unlockedIconsGrid.layoutManager = GridLayoutManager(this, 3)
        // Disabilita lo scroll interno del RecyclerView per non confliggere con la ScrollView generale
        unlockedIconsGrid.isNestedScrollingEnabled = false
        unlockedIconsGrid.setHasFixedSize(true)

        sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)

        // CARICAMENTO DATI
        // Leggiamo quello che HomeUser ha scaricato nelle SharedPreferences
        loadUIFromPreferences()

        btnBack.setOnClickListener { finish() }
    }

    private fun loadUIFromPreferences() {
        val completedActivities = sharedPreferences.getInt(KEY_COMPLETED_ACTIVITIES, 0)
        val dayCount = sharedPreferences.getInt(KEY_DAY_COUNT, 0)

        updateBadgeUI(completedActivities)
        updateIconsUI(dayCount)
    }

    private fun updateBadgeUI(totalActivities: Int) {
        val badgeLevel = totalActivities / badgeThreshold
        val nextBadgeGoal = (badgeLevel + 1) * badgeThreshold

        badgeProgressText.text = getString(R.string.progressBarBadge, totalActivities, nextBadgeGoal)
        badgeImage.setImageResource(getBadgeImage(badgeLevel))
    }

    private fun updateIconsUI(dayCount: Int) {
        // Trova il prossimo obiettivo
        val nextGoal = unlockThresholds.firstOrNull { it > dayCount } ?: 999

        profileDaysText.text = getString(R.string.days_progress_format, dayCount, nextGoal)

        // Calcolo icone sbloccate basato sulle soglie superate
        val thresholdsPassed = unlockThresholds.count { dayCount >= it }

        // NOTA: Se vuoi che la prima icona sia sempre sbloccata (anche a 0 giorni), metti:
        // val unlockedCount = (1 + thresholdsPassed).coerceAtMost(iconImages.size)
        // Se vuoi che la prima si sblocchi solo al giorno 1, usa:
        val unlockedCount = thresholdsPassed.coerceAtMost(iconImages.size)

        // Prepara lista visuale (Immagine Reale vs Lucchetto)
        val iconsToShow = iconImages.mapIndexed { index, resId ->
            if (index < unlockedCount) resId else R.drawable.lock_svgrepo_com
        }

        // Creazione e assegnazione Adapter
        val adapter = IconsAdapter(this, iconsToShow) { position ->
            // Callback eseguita al click
            if (position < unlockedCount) {
                saveProfileIconSelection(position)
            } else {
                Toast.makeText(this, "${getString(R.string.unlock_icon_toast_prefix)} $nextGoal ${getString(R.string.unlock_icon_toast_suffix)}", Toast.LENGTH_SHORT).show()            }
        }

        unlockedIconsGrid.adapter = adapter
    }

    private fun saveProfileIconSelection(position: Int) {
        // 1. Salva selezione locale
        sharedPreferences.edit {
            putInt("selectedProfileImage", iconImages[position])
        }

        // 2. Salva selezione su Firestore
        val currentEmail = auth.currentUser?.email ?: return
        db.collection("users")
            .whereEqualTo("email", currentEmail)
            .limit(1)
            .get()
            .addOnSuccessListener { qs ->
                qs.documents.firstOrNull()?.reference
                    ?.set(mapOf("profileImageKey" to iconKeys.getOrElse(position) { "user_icon1" }), SetOptions.merge())
                    ?.addOnSuccessListener {
                        Toast.makeText(this, getString(R.string.saving_ok), Toast.LENGTH_SHORT).show()                    }
            }
    }

    private fun getBadgeImage(level: Int): Int {
        return when (level) {
            0 -> R.drawable.badge1
            1 -> R.drawable.badge2
            2 -> R.drawable.badge3
            else -> R.drawable.badge_max
        }
    }

}