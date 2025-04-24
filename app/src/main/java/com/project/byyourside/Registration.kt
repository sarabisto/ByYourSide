package com.project.byyourside

import android.os.Bundle
import android.widget.RadioButton
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class Registration : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_registration)

        // Collega il radio_selector ai RadioButton (bollini verdi)
        val userRadio = findViewById<RadioButton>(R.id.User)
        val caregiverRadio = findViewById<RadioButton>(R.id.Caregiver)

        userRadio.buttonTintList = ContextCompat.getColorStateList(this, R.drawable.radio_selector)
        caregiverRadio.buttonTintList = ContextCompat.getColorStateList(this, R.drawable.radio_selector)
    }
}