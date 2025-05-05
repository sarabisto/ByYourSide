package com.project.byyourside

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.view.menu.MenuView.ItemView
import androidx.core.view.GravityCompat
import androidx.credentials.webauthn.Cbor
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
    }

    abstract fun getLayoutResource(): Int
    abstract fun setupSpecificViews()

    fun setupCommonViews(){
        navigationDrawer()
        natigationListener()
    }

    fun navigationDrawer(){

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

    val callback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            if (::drawerLayout.isInitialized && drawerLayout.isDrawerOpen(GravityCompat.START)) {
                drawerLayout.closeDrawer(GravityCompat.START)
            } else {
                isEnabled = false // Disabilita temporaneamente per evitare ricorsione
                onBackPressedDispatcher.onBackPressed()
            }
        }
    }

    fun natigationListener(){
        navigationView.setNavigationItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_logout -> {
                    logoutUser()
                    true
                }
                R.id.action_search -> {
                    if (menuItem.title == "Cerca Caregiver") {
                        startActivity(Intent(this, HomeCaregiver::class.java))
                    } else {
                        startActivity(Intent(this, HomeCaregiver::class.java))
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
                FirebaseAuth.getInstance().signOut()  // Esempio con Firebase
                startActivity(Intent(this, Login::class.java))
                finish()
            }
            .setNegativeButton("No", null)
            .show()
    }

    fun setupGreetingText(){
        val greetingText = findViewById<TextView>(R.id.greetingText)
        // Ottieni un riferimento al menu della NavigationView
        val menu = navigationView.menu
        // Trova l'elemento del menu per ID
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
                        greetingText.text = "Ciao, $name!"

                        val userType = document.getString("userType") ?: "user"
                        searchMenuItem?.title = if (userType == "User") "Cerca Caregiver" else "Cerca Utente"

                    } else {
                        greetingText.text = "Ciao, Utente!"
                    }
                }
                .addOnFailureListener {
                    greetingText.text = "Ciao, Utente!"
                }
        }
    }

}