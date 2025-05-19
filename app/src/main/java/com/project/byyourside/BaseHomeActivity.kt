package com.project.byyourside

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.navigation.NavigationView
import com.google.firebase.auth.FirebaseAuth

abstract class BaseHomeActivity:AppCompatActivity() {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var navigationView: NavigationView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(getLayoutResource())

        setupCommonViews()
        setupSpecificViews()
        setupGreetingText()
        startListenerChat()
    }

    abstract fun getLayoutResource(): Int
    abstract fun setupSpecificViews()

    private fun setupCommonViews(){
        navigationDrawer()
        navigationListener()
        bottomNavigationListener()

    }

    private fun navigationDrawer(){

        drawerLayout = findViewById(R.id.drawer_layout)
        navigationView = findViewById(R.id.navigationView)

        navigationView.setNavigationItemSelectedListener { menuItem ->
            // Handle menu item selected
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
                isEnabled = false // Disabilita temporaneamente per evitare ricorsione
                onBackPressedDispatcher.onBackPressed()
            }
        }
    }

    private fun navigationListener(){
        navigationView.setNavigationItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_logout -> {
                    logoutUser()
                    true
                }
                R.id.action_search -> {
                    val menuItemTitle = menuItem.title.toString()
                    if (menuItemTitle == "Cerca Caregiver") {
                        startActivity(Intent(this, SearchCaregiverActivity::class.java))
                    } else if (menuItemTitle == "Cerca Utente") {
                        startActivity(Intent(this, SearchUserActivity::class.java))
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun logoutUser() {
        AlertDialog.Builder(this)
            .setTitle("Logout")
            .setMessage("Sei sicuro di voler uscire?")
            .setPositiveButton("Sì") { _, _ ->
                stopService(Intent(this, ChatListenerService::class.java))
                FirebaseAuth.getInstance().signOut()  // Esempio con Firebase
                startActivity(Intent(this, Login::class.java))
                finish()
            }
            .setNegativeButton("No", null)
            .show()
    }

    private fun setupGreetingText(){
        val greetingText = findViewById<TextView>(R.id.greetingText)

        val headerView = navigationView.getHeaderView(0)
        val nameSurnameText = headerView.findViewById<TextView>(R.id.textViewName)
        val emailText = headerView.findViewById<TextView>(R.id.textViewEmail)

        val menu = navigationView.menu
        val searchMenuItem = menu.findItem(R.id.action_search)

        val user = FirebaseAuth.getInstance().currentUser
        val email = user?.email

        if (email != null) {
            val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
            db.collection("users")
                .whereEqualTo("email", email)
                .get()
                .addOnSuccessListener { result ->
                    if (!result.isEmpty) {
                        val document = result.documents[0]
                        val name = document.getString("name")?.replaceFirstChar { it.uppercaseChar() } ?: "Utente"
                        val surname = document.getString("surname")?.replaceFirstChar { it.uppercaseChar() } ?: "Utente"
                        greetingText.text = getString(R.string.greeting_message, name)

                        val userType = document.getString("userType") ?: "user"
                        searchMenuItem?.title = if (userType == "User") "Cerca Caregiver" else "Cerca Utente"

                        nameSurnameText.text = getString(R.string.full_name_format, name, surname)
                        emailText.text = email

                        val caregiverInfoText = headerView.findViewById<TextView>(R.id.textViewCaregiverInfo)

                        if (userType == "User") {
                            db.collection("relazioni")
                                .whereEqualTo("userId", email)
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
                                                    .addOnSuccessListener { result ->
                                                        val doc = result.documents[0]
                                                        val caregiverName =
                                                            doc.getString("name")
                                                                ?.replaceFirstChar { it.uppercaseChar() }
                                                                ?: ""
                                                        val caregiverSurname =
                                                            doc.getString("surname")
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
                    } else {
                        greetingText.text = getString(R.string.greeting_message, "Utente")
                    }
                }
                .addOnFailureListener {
                    greetingText.text = getString(R.string.greeting_message, "Utente")
                }
        }
    }

    private fun bottomNavigationListener(){

        val bottomNav = findViewById<com.google.android.material.bottomnavigation.BottomNavigationView>(R.id.bottom_navigation)
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_chat -> {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    db.collection("users")
                        .whereEqualTo("email", FirebaseAuth.getInstance().currentUser?.email)
                        .get()
                        .addOnSuccessListener { result ->
                            if (!result.isEmpty) {
                                val document = result.documents[0]
                                val userType = document.getString("userType") ?: "user"
                                if(userType == "User"){
                                    startActivity(Intent(this, ChatActivity::class.java).apply {
                                        putExtra(ChatActivity.TYPE, "User")
                                    })
                                }
                                else{
                                    startActivity(Intent(this, SelezionaUtenteActivity::class.java).apply {
                                        putExtra(ChatActivity.TYPE, "Caregiver")
                                    })
                                }
                            }
                        }
                    true
                }
                R.id.nav_notifications -> {
                    Toast.makeText(this, "Notifiche (coming soon)", Toast.LENGTH_SHORT).show()
                    true
                }
                R.id.nav_rewards -> {
                    Toast.makeText(this, "Premi (coming soon)", Toast.LENGTH_SHORT).show()
                    true
                }
                else -> false
            }
        }
        bottomNav.menu.findItem(R.id.nav_chat).isChecked = false
    }

    private fun startListenerChat(){
        startForegroundService(Intent(this, ChatListenerService::class.java))
    }

}