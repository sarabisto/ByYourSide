package com.project.byyourside

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.navigation.NavigationView

class HomeCaregiver: BaseHomeActivity(){

    override fun getLayoutResource(): Int = R.layout.activity_home_caregiver

    override fun setupSpecificViews() {
        setupAddActivity()
    }

    fun setupAddActivity(){
        val fabAddActivity = findViewById<ExtendedFloatingActionButton>(R.id.fabAddActivity)
        fabAddActivity.setOnClickListener {
            startActivity(Intent(this, AddActivity::class.java))
        }
    }

}