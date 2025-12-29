package com.project.byyourside.gamification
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
import com.project.byyourside.R

/**
 * Activity che gestisce la sezione di Gamification per l'Utente.
 *
 * Questa schermata visualizza i progressi dell'utente su due fronti paralleli:
 * 1. **Badge di Livello:** Assegnati in base al numero totale di attività completate (progressione lineare).
 * 2. **Icone Sbloccabili:** Assegnate in base ai giorni con tutte le attività completate.
 *
 * I dati di progresso (`completedActivities`, `day_count`) vengono letti dalle [SharedPreferences],
 *
 * Permette inoltre all'utente di selezionare una delle icone sbloccate come proprio avatar.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class GamificationActivity : AppCompatActivity() {

    // UI Components
    private lateinit var badgeImage: ImageView
    private lateinit var badgeProgressText: TextView
    private lateinit var profileDaysText: TextView
    private lateinit var unlockedIconsGrid: RecyclerView
    private lateinit var btnBack: ImageButton

    // SharedPreferences
    private lateinit var sharedPreferences: SharedPreferences
    private val prefsName = "UserProgress"
    private val keyCompletedActivity = "completedActivities"
    private val keyDayCount = "day_count"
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

    /**
     * Inizializzazione dell'Activity.
     * Configura il RecyclerView a griglia (3 colonne) e carica i dati utente.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_gamification)

        // Init UI
        badgeImage = findViewById(R.id.badgeImage)
        badgeProgressText = findViewById(R.id.badgeProgressText)
        profileDaysText = findViewById(R.id.profileDaysText)
        unlockedIconsGrid = findViewById(R.id.unlockedIconsGrid)
        btnBack = findViewById(R.id.btnBackGamification)


        unlockedIconsGrid.layoutManager = GridLayoutManager(this, 3)
        unlockedIconsGrid.isNestedScrollingEnabled = false
        unlockedIconsGrid.setHasFixedSize(true)

        sharedPreferences = getSharedPreferences(prefsName, MODE_PRIVATE)

        loadUIFromPreferences()

        btnBack.setOnClickListener { finish() }
    }

    /**
     * Recupera le statistiche dell'utente dalle preferenze locali e aggiorna la UI.
     *
     * Legge:
     * - `completedActivities`: Totale task finiti.
     * - `day_count`: Totale giorni di attività completate.
     */
    private fun loadUIFromPreferences() {
        val completedActivities = sharedPreferences.getInt(keyCompletedActivity, 0)
        val dayCount = sharedPreferences.getInt(keyDayCount, 0)

        updateBadgeUI(completedActivities)
        updateIconsUI(dayCount)
    }

    /**
     * Calcola e visualizza il livello del Badge.
     *
     * Il livello è calcolato dividendo il totale attività per [badgeThreshold].
     * Es: 120 attività / 50 = Livello 2 (Badge 2).
     *
     * Mostra anche il progresso verso il prossimo livello (es. "120 / 150").
     *
     * @param totalActivities Numero totale di attività completate dall'utente.
     */
    private fun updateBadgeUI(totalActivities: Int) {
        val badgeLevel = totalActivities / badgeThreshold
        val nextBadgeGoal = (badgeLevel + 1) * badgeThreshold

        badgeProgressText.text = getString(R.string.progressBarBadge, totalActivities, nextBadgeGoal)
        badgeImage.setImageResource(getBadgeImage(badgeLevel))
    }

    /**
     * Gestisce la logica di sblocco delle icone in base ai giorni completati.
     *
     * 1. Confronta `dayCount` con la lista [unlockThresholds].
     * 2. Determina quante icone sono sbloccate.
     * 3. Prepara una lista visuale:
     * - Se sbloccata -> Mostra l'immagine reale ([iconImages]).
     * - Se bloccata -> Mostra un lucchetto (`lock_svgrepo_com`).
     * 4. Configura l'Adapter con un listener che permette di selezionare solo le icone sbloccate.
     *
     * @param dayCount Numero di giorni accumulati dall'utente.
     */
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
                Toast.makeText(this, "${getString(R.string.unlock_icon_toast_prefix)} $nextGoal ${getString(
                    R.string.unlock_icon_toast_suffix
                )}", Toast.LENGTH_SHORT).show()            }
        }

        unlockedIconsGrid.adapter = adapter
    }

    /**
     * Salva l'icona selezionata sia localmente che su Firestore.
     *
     * @param position L'indice dell'icona cliccata, usato per recuperare la chiave stringa da [iconKeys].
     */
    private fun saveProfileIconSelection(position: Int) {
        val key = iconKeys.getOrElse(position) { "user_icon1" }

        sharedPreferences.edit {
            putString("selectedProfileImageKey", key)
        }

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

    /**
     * Helper per mappare il livello numerico calcolato alla risorsa drawable del badge.
     *
     * @param level Il livello calcolato (0, 1, 2, ecc.).
     * @return L'ID della risorsa drawable corrispondente.
     */
    private fun getBadgeImage(level: Int): Int {
        return when (level) {
            0 -> R.drawable.badge1
            1 -> R.drawable.badge2
            2 -> R.drawable.badge3
            else -> R.drawable.badge_max
        }
    }

}