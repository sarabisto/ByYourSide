package com.project.byyourside.util

import com.project.byyourside.R

object ProfileIcons {
    // mappa chiave salvata in Firestore al corrispondente drawable locale
    fun fromKey(key: String?): Int {
        return when (key) {
            "user_icon1" -> R.drawable.user_icon1
            "user_icon2" -> R.drawable.user_icon2
            "user_icon3" -> R.drawable.user_icon3
            "user_icon4" -> R.drawable.user_icon4
            "user_icon5" -> R.drawable.user_icon5
            "user_icon6" -> R.drawable.user_icon6
            "user_icon7" -> R.drawable.user_icon7
            "user_icon8" -> R.drawable.user_icon8
            "user_icon9" -> R.drawable.user_icon9
            "caregiver_icon1" -> R.drawable.caregiver_icon1
            "caregiver_icon2" -> R.drawable.caregiver_icon2
            "caregiver_icon3" -> R.drawable.caregiver_icon3
            "caregiver_icon4" -> R.drawable.caregiver_icon4
            "caregiver_icon5" -> R.drawable.caregiver_icon5
            "caregiver_icon6" -> R.drawable.caregiver_icon6
            "caregiver_icon7" -> R.drawable.caregiver_icon7
            "caregiver_icon8" -> R.drawable.caregiver_icon8
            "caregiver_icon9" -> R.drawable.caregiver_icon9
            else -> R.drawable.person_circle
        }
    }
}