package com.project.byyourside

import android.content.Intent
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton

class HomeCaregiver: BaseHomeActivity(){

    override fun getLayoutResource(): Int = R.layout.activity_home_caregiver

    override fun setupSpecificViews() {
        setupAddActivity()
    }

    private fun setupAddActivity(){
        val fabAddActivity = findViewById<ExtendedFloatingActionButton>(R.id.fabAddActivity)
        fabAddActivity.setOnClickListener {
            startActivity(Intent(this, AddActivity::class.java))
        }
    }

}