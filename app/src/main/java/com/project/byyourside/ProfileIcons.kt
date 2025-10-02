package com.project.byyourside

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
            else -> R.drawable.person_circle
        }
    }
}