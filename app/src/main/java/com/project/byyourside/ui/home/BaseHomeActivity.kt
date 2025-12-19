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

abstract class BaseHomeActivity : AppCompatActivity() {

    // View components
    private lateinit var drawerLayout: DrawerLayout
    private lateinit var navigationView: NavigationView
    private lateinit var unreadMessagesBadge: BadgeDrawable
    private lateinit var unreadNotificationsBadge: BadgeDrawable

    // Firebase & Data
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val currentUserEmail get() = auth.currentUser?.email ?: ""

    // Listeners
    private val activeUnreadListeners = mutableMapOf<String, ListenerRegistration>()
    private var notificationsListener: ListenerRegistration? = null
    private var revocationListener: ListenerRegistration? = null

    // Data state
    private val unreadMessages = mutableMapOf<String, Int>()
    private var currentUserType: String? = null
    private var currentUserName: String? = null
    private var currentUserSurname: String? = null

    // Constants
    companion object {
        private const val NOTIFICATION_PERMISSION_REQUEST_CODE = 1001
        private const val PREFS_NAME = "UserProgress"
        private const val TAG = "BaseHomeActivity"
    }

    abstract fun getLayoutResource(): Int
    abstract fun setupSpecificViews()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(getLayoutResource())

        initializeSecurity()
        setupCommonViews()
        setupSpecificViews()

    }

    private fun initializeSecurity() {
        forceTokenRefreshOrLogout()
        startRevocationListener()
    }
    private fun setupCommonViews(){
        navigationDrawer()
        navigationListener()
        bottomNavigationListener()
        setupGreetingText()
        setupUnreadBadge()
        updateNotificationBadge()
        requestNotificationPermission()
    }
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
                val headerView = navigationView.getHeaderView(0)
                val profileImageView = headerView.findViewById<ImageView>(R.id.imageViewProfile)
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

    private fun setupGreetingText(){
        val greetingText = findViewById<TextView>(R.id.greetingText)

        val headerView = navigationView.getHeaderView(0)
        val nameSurnameText = headerView.findViewById<TextView>(R.id.textViewName)
        val emailText = headerView.findViewById<TextView>(R.id.textViewEmail)
        val profileImageView = headerView.findViewById<ImageView>(R.id.imageViewProfile)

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
                    val caregiverInfoText = headerView.findViewById<TextView>(R.id.textViewCaregiverInfo)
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

    private fun setupUnreadBadge() {
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_navigation)
        unreadMessagesBadge = bottomNav.getOrCreateBadge(R.id.nav_chat)
        unreadMessagesBadge.isVisible = false
        unreadNotificationsBadge = bottomNav.getOrCreateBadge(R.id.nav_notifications)
        unreadNotificationsBadge.isVisible = false
    }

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

    private fun updateUnreadBadge() {
        val totalUnread = unreadMessages.values.sum()
        if (totalUnread > 0 ) {
            unreadMessagesBadge.number = totalUnread
            unreadMessagesBadge.isVisible = true
        } else {
            unreadMessagesBadge.isVisible = false
        }
    }

    private fun clearListenersAndCountsChat() {
        activeUnreadListeners.values.forEach { it.remove() }
        activeUnreadListeners.clear()
        unreadMessages.clear()
        Log.d("BadgeDebug", "Cleared caregiver listeners and counts.")
    }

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

    protected fun showSetAlarmsMenuItem(show: Boolean) {
        val menu = navigationView.menu
        val setAlarmsMenuItem = menu.findItem(R.id.action_set_alarms)
        setAlarmsMenuItem?.isVisible = show
    }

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

    override fun onDestroy() {
        super.onDestroy()
        activeUnreadListeners.values.forEach { it.remove() }
        activeUnreadListeners.clear()
        notificationsListener?.remove()
        revocationListener?.remove()
    }

    override fun onResume(){
        super.onResume()
        forceTokenRefreshOrLogout()
        updateUnreadBadge()
        updateNotificationBadge()
        syncUserData()
    }
}