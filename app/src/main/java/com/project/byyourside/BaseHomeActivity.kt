package com.project.byyourside

import android.os.Bundle
import android.widget.TextView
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
    }

    abstract fun getLayoutResource(): Int
    abstract fun setupSpecificViews()

    fun setupCommonViews(){
        navigationDrawer()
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

    fun setupGreetingText(){
        val greetingText = findViewById<TextView>(R.id.greetingText)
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