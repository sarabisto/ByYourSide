package com.project.byyourside.ui.home

import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.badge.BadgeDrawable
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.navigation.NavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import android.Manifest
import com.project.byyourside.alarm.AlarmScheduler
import com.project.byyourside.gamification.CaregiverExtrasActivity
import com.project.byyourside.ui.auth.ChangePasswordActivity
import com.project.byyourside.ui.chat.ChatActivity
import com.project.byyourside.gamification.GamificationActivity
import com.project.byyourside.ui.auth.Login
import com.project.byyourside.ui.notifications.NotificationsActivity
import com.project.byyourside.util.ProfileIcons
import com.project.byyourside.R
import com.project.byyourside.ui.search.SearchCaregiverActivity
import com.project.byyourside.ui.search.SearchUserActivity
import com.project.byyourside.ui.search.SelezionaUtenteActivity
import androidx.core.content.edit

/**
 * Activity base astratta per le Home (User e Caregiver).
 *
 * Centralizza tutta la logica comune di:
 * - Navigation Drawer (menu laterale) e gestione back press
 * - BottomNavigation (chat, notifiche, premi/extras)
 * - Badge per messaggi non letti e notifiche non lette
 * - Greeting/header (nome, email, immagine profilo) con dati da Firestore e fallback SharedPreferences
 * - Richiesta permesso notifiche (POST_NOTIFICATIONS)
 * - Sicurezza sessione: refresh token + listener di revoca (logout forzato se token revocato)
 * - Sync dati utente in SharedPreferences (nome completo, contatori gamification, ruolo, immagine)
 *
 * Classi che estendono questo kt devono:
 * - fornire il layout tramite [getLayoutResource]
 * - inizializzare le view specifiche tramite [setupSpecificViews]
 *
 * Collection:
 * - `users`: profilo utente (name, surname, userType, profileImageKey, contatori gamification)
 * - `relazioni`: per determinare chat e caregiver associato
 * - `chats/{chatId}/messages`: conteggio messaggi non letti (read=false)
 * - `notifications`: conteggio notifiche non lette (read=false)
 * - `authRevocations`: revoca token/sessione
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
abstract class BaseHomeActivity : AppCompatActivity() {

    // View components:
    //DrawerLayout principale per il menu laterale.
    private lateinit var drawerLayout: DrawerLayout
    //NavigationView che contiene le voci del menu laterale.
    private lateinit var navigationView: NavigationView
    private lateinit var unreadMessagesBadge: BadgeDrawable
    private lateinit var unreadNotificationsBadge: BadgeDrawable

    // Firebase & Data
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val currentUserEmail get() = auth.currentUser?.email ?: ""

    // Listeners:
    //Listener attivi per conteggio messaggi non letti, uno per chatId (caregiver: N chat; user: 1 chat).
    private val activeUnreadListeners = mutableMapOf<String, ListenerRegistration>()
    //Listener realtime per notifiche non lette.
    private var notificationsListener: ListenerRegistration? = null
    private var revocationListener: ListenerRegistration? = null

    // Data state:
    // Mappa chatId -> numero messaggi non letti. Usata per costruire il badge totale.
    private val unreadMessages = mutableMapOf<String, Int>()
    private var currentUserType: String? = null
    private var currentUserName: String? = null
    private var currentUserSurname: String? = null

    // Constants
    companion object {
        private const val NOTIFICATION_PERMISSION_REQUEST_CODE = 1001
        //Nome SharedPreferences usato nell’app.
        private const val PREFS_NAME = "UserProgress"
        //Tag per Logcat.
        private const val TAG = "BaseHomeActivity"
    }

    //Layout della Home concreta (User/Caregiver).
    abstract fun getLayoutResource(): Int
    //Setup delle view specifiche della Home concreta (User/Caregiver).
    abstract fun setupSpecificViews()

    /**
     * Inizializza:
     * - layout della Home concreta
     * - sicurezza sessione (refresh token + listener revoca)
     * - componenti UI comuni (drawer, bottom nav, greeting, badge, permessi)
     * - componenti specifici della Home concreta
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(getLayoutResource())

        initializeSecurity()
        setupCommonViews()
        setupSpecificViews()

    }

    /**
     * Inizializza il blocco “sicurezza sessione”:
     * - refresh token (logout se fallisce)
     * - listener su authRevocations per logout in caso di revoca
     */
    private fun initializeSecurity() {
        forceTokenRefreshOrLogout()
        startRevocationListener()
    }

    /**
     * Inizializza tutti i componenti comuni condivisi tra HomeUser e HomeCaregiver.
     */
    private fun setupCommonViews(){
        navigationDrawer()
        navigationListener()
        bottomNavigationListener()
        setupGreetingText()
        setupUnreadBadge()
        updateNotificationBadge()
        requestNotificationPermission()
    }

    /**
     * Richiede il permesso POST_NOTIFICATIONS su Android 13+ (TIRAMISU).
     * Se l’utente ha negato in passato, mostra un dialog di rationale.
     */
    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                if (shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                    AlertDialog.Builder(this)
                        .setTitle(R.string.notification_permission_title)
                        .setMessage(R.string.notification_permission_message)
                        .setPositiveButton(R.string.notification_permission_allow) { _, _ ->
                            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFICATION_PERMISSION_REQUEST_CODE)
                        }
                        .setNegativeButton(R.string.annulla, null)
                        .show()
                } else {
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
                }
            }
        }
    }

    /**
     * Callback risultato richiesta permessi.
     * Qui gestisce solo il permesso notifiche (POST_NOTIFICATIONS).
     */
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1001) {
            val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
            if (granted) {
                Log.d("Permissions", "Permesso notifiche CONCESSO")
            } else {
                Log.d("Permissions", "Permesso notifiche NEGATO")
            }
        }
    }

    /**
     * Inizializza la NavigationDrawer:
     * - setup drawerLayout e navigationView
     * - registra callback per gestire il back (chiude drawer se aperto)
     */
    private fun navigationDrawer(){
        drawerLayout = findViewById(R.id.drawer_layout)
        navigationView = findViewById(R.id.navigationView)

        navigationView.setNavigationItemSelectedListener { menuItem ->
            menuItem.isChecked = true
            drawerLayout.closeDrawer(GravityCompat.START)
            true
        }
        onBackPressedDispatcher.addCallback(this, callback)
    }

    /** Callback back press: se il drawer è aperto lo chiude, altrimenti delega al sistema. */
    private val callback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            if (::drawerLayout.isInitialized && drawerLayout.isDrawerOpen(GravityCompat.START)) {
                drawerLayout.closeDrawer(GravityCompat.START)
            } else {
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
            }
        }
    }

    /**
     * Gestione click sulle voci del menu laterale (drawer).
     * Alcune voci cambiano comportamento in base al ruolo (User/Caregiver).
     */
    private fun navigationListener(){
        navigationView.setNavigationItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_set_alarms -> {
                    startActivity(Intent(this, AlarmScheduler::class.java).apply {
                        putExtra("MANUAL_MODE", true)
                    })
                    true
                }
                R.id.action_logout -> {
                    logoutUser()
                    true
                }
                R.id.action_search -> {
                    if (currentUserType == "User") {
                        startActivity(Intent(this, SearchCaregiverActivity::class.java).apply {
                            putExtra("name", currentUserName)
                            putExtra("surname", currentUserSurname)
                        })
                    } else {
                        startActivity(Intent(this, SearchUserActivity::class.java).apply {
                            putExtra("name", currentUserName)
                            putExtra("surname", currentUserSurname)
                        })
                    }
                    true
                }
                R.id.action_change_password -> {
                    startActivity(Intent(this, ChangePasswordActivity::class.java))
                    true
                }
                R.id.action_ongoing_activities -> {
                    if (currentUserType == "User") {
                        val intent = Intent(this, UserStatusActivitiesActivity::class.java)
                        intent.putExtra("email", currentUserEmail)
                        intent.putExtra("status", "to_do")
                        startActivity(intent)
                    }
                    true
                }
                else -> false
            }
        }
    }

    /**
     * Mostra un dialog di conferma e, se confermato, esegue logout e naviga a [Login].
     */
    private fun logoutUser() {
        AlertDialog.Builder(this)
            .setTitle(R.string.logout)
            .setMessage(R.string.logout_confirm_message)
            .setPositiveButton(R.string.dialog_yes) { _, _ ->
                FirebaseAuth.getInstance().signOut()
                startActivity(Intent(this, Login::class.java))
                finish()
            }
            .setNegativeButton(R.string.dialog_no, null)
            .show()
    }

    /**
     * Sincronizza dati utente da Firestore in SharedPreferences:
     * - nome completo (completeName)
     * - ruolo (isUser)
     * - contatori gamification (completedActivities, day_count) solo per User
     * - immagine profilo (selectedProfileImage / key)
     *
     * Serve come cache e come base per altre schermate (es. gamification).
     */
    private fun syncUserData() {
        val userEmail = currentUserEmail
        if (userEmail.isEmpty()) return

        db.collection("users")
            .whereEqualTo("email", userEmail)
            .limit(1)
            .get()
            .addOnSuccessListener { res ->
                val doc = res.documents.firstOrNull() ?: return@addOnSuccessListener

                // 1. Aggiornamento UI (Icona)
                val key = doc.getString("profileImageKey")
                val profileImageView = findViewById<ImageView>(R.id.imageViewProfile)
                profileImageView.setImageResource(ProfileIcons.fromKey(key))

                // 2. Aggiornamento SharedPreferences (Dati utente e Gamification)
                val name = doc.getString("name") ?: ""
                val surname = doc.getString("surname") ?: ""
                val completeName = getString(R.string.full_name_format, name, surname)
                val type = doc.getString("userType") ?: "User"

                // Edit SharedPreferences
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit {
                    putString("completeName", completeName)

                    if (type == "User") {
                        val completedActivities = doc.getLong("completedActivities")?.toInt() ?: 0
                        val dayCount = doc.getLong("day_count")?.toInt() ?: 0

                        putInt("completedActivities", completedActivities)
                        putInt("day_count", dayCount)
                        putBoolean("isUser", true)

                        Log.d(TAG, "Sync User: Activities=$completedActivities, Days=$dayCount")
                    } else {
                        putBoolean("isUser", false)
                        Log.d(TAG, "Sync Caregiver: $completeName")
                    }

                    // Salva anche l'immagine selezionata localmente per fallback futuri
                    val iconRes = ProfileIcons.fromKey(key)
                    putInt("selectedProfileImage", iconRes)

                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Errore syncUserData: ${e.message}")
            }
    }

    /**
     * Imposta greeting, drawer header e comportamenti legati al tipo utente:
     * - recupera profilo da `users`
     * - imposta nome/email e immagine
     * - aggiorna titoli/visibilità menu (es. search caregiver/user, ongoing_activities)
     * - per User mostra info caregiver associato (da `relazioni`)
     * - avvia listener badge chat (messaggi non letti)
     */
    private fun setupGreetingText(){
        val greetingText = findViewById<TextView>(R.id.greetingText)

        val nameSurnameText = findViewById<TextView>(R.id.textViewName)
        val emailText = findViewById<TextView>(R.id.textViewEmail)
        val profileImageView = findViewById<ImageView>(R.id.imageViewProfile)

        val sharedPreferences = getSharedPreferences("UserProgress", MODE_PRIVATE)
        val savedImageKey = sharedPreferences.getString("selectedProfileImageKey", null)
        val finalImageResId = ProfileIcons.fromKey(savedImageKey)
        profileImageView.setImageResource(finalImageResId)

        val menu = navigationView.menu
        val searchMenuItem = menu.findItem(R.id.action_search)

        db.collection("users")
            .whereEqualTo("email", currentUserEmail)
            .get()
            .addOnSuccessListener { result ->
                if (!result.isEmpty) {
                    val document = result.documents[0]
                    currentUserName = document.getString("name")?.replaceFirstChar { it.uppercaseChar() } ?: "Utente"
                    currentUserSurname = document.getString("surname")?.replaceFirstChar { it.uppercaseChar() } ?: "Utente"
                    greetingText.text = getString(R.string.greeting_message, currentUserName)

                    currentUserType = document.getString("userType") ?: "user"
                    // Mostra "Attività in corso" solo agli utenti (non ai caregiver)
                    navigationView.menu.findItem(R.id.action_ongoing_activities)?.isVisible = (currentUserType == "User")

                    searchMenuItem?.title = if (currentUserType == "User") {
                        getString(R.string.search_caregiver)
                    } else {
                        getString(R.string.search_user)
                    }

                    nameSurnameText.text = getString(R.string.full_name_format, currentUserName, currentUserSurname)
                    emailText.text = currentUserEmail

                    val profileKey = document.getString("profileImageKey")
                    profileImageView.setImageResource(ProfileIcons.fromKey(profileKey))

                    // setup badge chat
                    setupUnreadMessagesListener()

                    // setup caregiver text sul drawer
                    val caregiverInfoText = findViewById<TextView>(R.id.textViewCaregiverInfo)
                    if (currentUserType == "User") {
                        db.collection("relazioni")
                            .whereEqualTo("userId", currentUserEmail)
                            .get()
                            .addOnSuccessListener { rel ->
                                if (rel.isEmpty) {
                                    caregiverInfoText.text = ""
                                } else {
                                    val relazione = rel.documents[0]
                                    if (relazione.exists()) {
                                        searchMenuItem?.isVisible = false
                                        val caregiverId = relazione.getString("caregiverId")
                                        if (caregiverId != null) {
                                            db.collection("users")
                                                .whereEqualTo("email", caregiverId)
                                                .get()
                                                .addOnSuccessListener { result2 ->
                                                    val doc = result2.documents.firstOrNull()
                                                    val caregiverName =
                                                        doc?.getString("name")
                                                            ?.replaceFirstChar { it.uppercaseChar() }
                                                            ?: ""
                                                    val caregiverSurname =
                                                        doc?.getString("surname")
                                                            ?.replaceFirstChar { it.uppercaseChar() }
                                                            ?: ""
                                                    caregiverInfoText.text = getString(R.string.full_name_format_caregiver, caregiverName, caregiverSurname)
                                                }
                                                .addOnFailureListener {
                                                    caregiverInfoText.text = getString(R.string.assignedCaregiver)
                                                }
                                        } else {
                                            caregiverInfoText.text = getString(R.string.assignedCaregiver)
                                        }
                                    } else {
                                        caregiverInfoText.text = ""
                                    }
                                }
                            }
                    }
                    val bottomNav = findViewById<BottomNavigationView>(
                        R.id.bottom_navigation
                    )
                    bottomNav.menu.findItem(R.id.nav_rewards)?.title =
                        if (currentUserType == "User") getString(R.string.rewards_tab_title) else getString(
                            R.string.extras_tab_title
                        )
                } else {
                    greetingText.text = getString(R.string.greeting_message, "Utente")
                }
            }
            .addOnFailureListener {
                greetingText.text = getString(R.string.greeting_message, "Utente")
            }
    }

    /**
     * Configura il comportamento della BottomNavigation:
     * - Chat: User -> [ChatActivity], Caregiver -> [SelezionaUtenteActivity]
     * - Notifiche: [NotificationsActivity]
     * - Premi/Extras: User -> [GamificationActivity], Caregiver -> [CaregiverExtrasActivity]
     */
    private fun bottomNavigationListener(){
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_navigation)
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_chat -> {
                    if(currentUserType == "User"){
                        startActivity(Intent(this, ChatActivity::class.java).apply {
                            putExtra(ChatActivity.TYPE, "User")
                        })
                    }
                    else{
                        startActivity(Intent(this, SelezionaUtenteActivity::class.java).apply {
                            putExtra(ChatActivity.TYPE, "Caregiver")
                        })
                    }
                    true
                }
                R.id.nav_notifications -> {
                    startActivity(Intent(this, NotificationsActivity::class.java))
                    true
                }
                R.id.nav_rewards -> {
                    if (currentUserType == "User") {
                        startActivity(Intent(this, GamificationActivity::class.java))
                    } else {
                        startActivity(Intent(this, CaregiverExtrasActivity::class.java))
                    }
                    true
                }
                else -> false
            }
        }
        bottomNav.menu.findItem(R.id.nav_chat).isChecked = false
    }

    /**
     * Inizializza i badge di chat e notifiche nella BottomNavigation.
     * Di default sono invisibili.
     */
    private fun setupUnreadBadge() {
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_navigation)
        unreadMessagesBadge = bottomNav.getOrCreateBadge(R.id.nav_chat)
        unreadMessagesBadge.isVisible = false
        unreadNotificationsBadge = bottomNav.getOrCreateBadge(R.id.nav_notifications)
        unreadNotificationsBadge.isVisible = false
    }

    /**
     * Avvia i listener realtime per il conteggio messaggi non letti.
     * - Se User: recupera caregiver dalla `relazioni`, costruisce chatId e ascolta `read=false`
     * - Se Caregiver: recupera tutti gli user associati e ascolta `read=false` per ogni chatId
     *
     * Il conteggio esclude i messaggi inviati dall’utente corrente (conta solo quelli ricevuti).
     */
    private fun setupUnreadMessagesListener() {
        Log.d("BadgeDebug", "Chat ID: $currentUserType")
        if(currentUserType=="User"){
            clearListenersAndCountsChat()
            db.collection("relazioni")
                .whereEqualTo("userId", currentUserEmail)
                .get()
                .addOnSuccessListener { relazioni->
                    if (relazioni.isEmpty) {
                        Log.d("BadgeDebug", "Nessuna relazione trovata per l'utente: $currentUserEmail")
                        updateUnreadBadge()
                        return@addOnSuccessListener
                    }
                    val relazione = relazioni.documents[0]
                    Log.d("relazione",relazioni.toString())
                    val caregiverId = relazione.getString("caregiverId") ?: ""
                    val chatId = listOf(currentUserEmail, caregiverId).sorted().joinToString("_")
                    Log.d("BadgeDebug", "Chat ID: $chatId")

                    val listener = db
                        .collection("chats/$chatId/messages")
                        .whereEqualTo("read", false)
                        .addSnapshotListener { messages, error->
                            if(error!=null) {
                                Log.e("BadgeDebug", "Errore snapshot: ${error.message}")
                                updateUnreadBadge()
                                return@addSnapshotListener
                            }
                            if(messages==null) {
                                updateUnreadBadge()
                                return@addSnapshotListener
                            }
                            val unreadCount = messages.documents.count{ doc ->
                                val senderId = doc.getString("senderId")
                                senderId != currentUserEmail
                            }
                            Log.d("BadgeDebug", "Unread in realtime: $unreadCount")
                            unreadMessages[chatId] = unreadCount
                            updateUnreadBadge()
                        }
                    activeUnreadListeners[chatId] = listener
                }.addOnFailureListener{
                    Log.e("BadgeDebug", "Errore recupero relazioni: ${it.message}")
                }

        }else{
            clearListenersAndCountsChat()
            db.collection("relazioni")
                .whereEqualTo("caregiverId", currentUserEmail)
                .get()
                .addOnSuccessListener { relazioni->

                    if (relazioni.isEmpty) {
                        Log.d("BadgeDebug", "Nessuna relazione trovata per il caregiver: $currentUserEmail")
                        updateUnreadBadge()
                        return@addOnSuccessListener
                    }

                    for(relazione in relazioni){
                        Log.d("relazione",relazioni.toString())
                        val userId = relazione.getString("userId") ?: ""
                        val chatId = listOf(currentUserEmail, userId).sorted().joinToString("_")
                        Log.d("BadgeDebug", "Chat ID: $chatId")

                        unreadMessages.putIfAbsent(chatId, 0)

                        val listener = db
                            .collection("chats/$chatId/messages")
                            .whereEqualTo("read", false)
                            .addSnapshotListener { messages, error->
                                if(error!=null) {
                                    Log.e("BadgeDebug", "Errore snapshot: ${error.message}")
                                    unreadMessages.remove(chatId)
                                    updateUnreadBadge()
                                    return@addSnapshotListener
                                }

                                if(messages==null) {
                                    unreadMessages[chatId] = 0
                                    updateUnreadBadge()
                                    return@addSnapshotListener
                                }
                                val unreadCount = messages.documents.count { doc ->
                                    val senderId = doc.getString("senderId")
                                    senderId != currentUserEmail
                                }
                                Log.d("BadgeDebug", "Unread from user in chat $chatId: $unreadCount")
                                unreadMessages[chatId] = unreadCount
                                updateUnreadBadge()
                            }
                        activeUnreadListeners[chatId] = listener
                    }
                    updateUnreadBadge()
                }
                .addOnFailureListener {
                    Log.e("BadgeDebug", "Errore recupero relazioni: ${it.message}")
                }
        }
    }


    /**
     * Aggiorna la visualizzazione del badge chat usando la somma dei messaggi non letti
     * su tutte le chat in [unreadMessages].
     */
    private fun updateUnreadBadge() {
        val totalUnread = unreadMessages.values.sum()
        if (totalUnread > 0 ) {
            unreadMessagesBadge.number = totalUnread
            unreadMessagesBadge.isVisible = true
        } else {
            unreadMessagesBadge.isVisible = false
        }
    }

    /**
     * Rimuove tutti i listener chat attivi e azzera i conteggi locali.
     * Utile quando cambia il tipo utente o si ricostruiscono i listener.
     */
    private fun clearListenersAndCountsChat() {
        activeUnreadListeners.values.forEach { it.remove() }
        activeUnreadListeners.clear()
        unreadMessages.clear()
        Log.d("BadgeDebug", "Cleared caregiver listeners and counts.")
    }

    /**
     * Listener realtime per il conteggio notifiche non lette (`read=false`).
     *
     * @param onResult callback che riceve il numero notifiche non lette
     */
    private fun setupUnreadNotificationsListener(onResult: (Int) -> Unit) {
        notificationsListener?.remove()

        notificationsListener = db.collection("notifications")
            .whereEqualTo("userId", currentUserEmail)
            .whereEqualTo("read", false)
            .addSnapshotListener { notifications,error ->
                if(error!=null){
                    Log.e("Notifications", "Errore durante l'ascolto delle notifiche: ${error.message}")
                    onResult(0)
                    return@addSnapshotListener
                }

                onResult(notifications?.size()?:0)
            }
    }

    /**
     * Aggiorna il badge delle notifiche collegandosi al listener realtime.
     */
    private fun updateNotificationBadge() {
        setupUnreadNotificationsListener { count ->
            if (count > 0) {
                unreadNotificationsBadge.number = count
                unreadNotificationsBadge.isVisible = true
            } else {
                unreadNotificationsBadge.isVisible = false
            }
        }
    }

    /**
     * Mostra o nasconde la voce “Imposta allarmi” nel menu del drawer.
     * Usata dalle Home concrete (User/Caregiver).
     */
    protected fun showSetAlarmsMenuItem(show: Boolean) {
        val menu = navigationView.menu
        val setAlarmsMenuItem = menu.findItem(R.id.action_set_alarms)
        setAlarmsMenuItem?.isVisible = show
    }

    /**
     * Listener di revoca sessione:
     * se `revokedAt` è successivo/uguale ad `auth_time` del token corrente, forza logout.
     */
    private fun startRevocationListener() {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        revocationListener?.remove()
        revocationListener = db
            .collection("authRevocations")
            .document(user.uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener

                val revokedAtTs = snapshot.getTimestamp("revokedAt") ?: return@addSnapshotListener
                val revokedAtSeconds = revokedAtTs.seconds

                // Leggi il token attuale (senza forzare refresh) per confrontare l'auth_time
                user.getIdToken(false).addOnSuccessListener { result ->
                    val authTimeClaim = result.claims["auth_time"]
                    val authTimeSeconds: Long = when (authTimeClaim) {
                        is Long -> authTimeClaim
                        is Int -> authTimeClaim.toLong()
                        is Double -> authTimeClaim.toLong()
                        is String -> authTimeClaim.toLongOrNull() ?: 0L
                        else -> 0L
                    }

                    // Se la revoca è successiva all'emissione del token => sessione vecchia => logout
                    val mustLogout = revokedAtSeconds >= authTimeSeconds
                    if (mustLogout) {
                        FirebaseAuth.getInstance().signOut()
                        startActivity(Intent(this, Login::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                        })
                        finish()
                    }
                    // Altrimenti: token più recente della revoca => utente ha già rifatto login => resta dentro.
                }
            }
    }

    /**
     * Forza il refresh del token.
     * Se fallisce (token revocato/invalidato), esegue logout e naviga al Login.
     */
    private fun forceTokenRefreshOrLogout() {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        // Forza un refresh del token: se è stato revocato lato server, qui fallisce
        user.getIdToken(true)
            .addOnFailureListener {
                // token invalidato → logout e vai al Login
                FirebaseAuth.getInstance().signOut()
                startActivity(Intent(this, Login::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                })
                finish()
            }
    }

    /**
     * Rimuove tutti i listener Firestore attivi per evitare memory leak.
     */
    override fun onDestroy() {
        super.onDestroy()
        activeUnreadListeners.values.forEach { it.remove() }
        activeUnreadListeners.clear()
        notificationsListener?.remove()
        revocationListener?.remove()
    }

    /**
     * Aggiorna dati e badge ogni volta che la Home torna in foreground.
     * Include anche un controllo sessione (refresh token).
     */
    override fun onResume(){
        super.onResume()
        forceTokenRefreshOrLogout()
        updateUnreadBadge()
        updateNotificationBadge()
        syncUserData()
    }
}