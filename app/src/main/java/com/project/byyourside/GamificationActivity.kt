package com.project.byyourside

import android.content.SharedPreferences
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class GamificationActivity : AppCompatActivity() {

    private lateinit var badgeImage: ImageView
    private lateinit var badgeProgressText: TextView
    private lateinit var profileDaysText: TextView
    private lateinit var unlockedIconsGrid: GridView
    private lateinit var sharedPreferences: SharedPreferences

    private val badgeThreshold = 50
    private val profileThreshold = 15

    // Tutte le icone profilo disponibili
    private val iconImages = listOf(
        R.drawable.user_icon1,
        R.drawable.user_icon2,
        R.drawable.user_icon3,
        R.drawable.user_icon4,
        R.drawable.user_icon5,
        R.drawable.user_icon6,
        R.drawable.user_icon7,
        R.drawable.user_icon8,
        R.drawable.user_icon9,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_gamification)

        sharedPreferences = getSharedPreferences("UserProgress", MODE_PRIVATE)

        badgeImage = findViewById(R.id.badgeImage)
        badgeProgressText = findViewById(R.id.badgeProgressText)
        profileDaysText = findViewById(R.id.profileDaysText)
        unlockedIconsGrid = findViewById(R.id.unlockedIconsGrid)

        val completed = sharedPreferences.getInt("completedActivities", 0)
        val days = sharedPreferences.getInt("consecutiveDays", 0)

        // Gestione badge
        val badgeLevel = completed / badgeThreshold
        val nextBadgeGoal = (badgeLevel + 1) * badgeThreshold
        badgeProgressText.text = getString(R.string.progressBarBadge,completed,nextBadgeGoal)
        badgeImage.setImageResource(getBadgeImage(badgeLevel))

        // Gestione sblocco icone profilo
        profileDaysText.text = getString(R.string.progressBarDays,days,profileThreshold)
        val unlockedCount = (days / profileThreshold) - 1  // es. 15 giorni = 0 sbloccate, 30 = 1, ...
        val iconsToShow = iconImages.mapIndexed { index, resId ->
            if (index <= unlockedCount) resId else R.drawable.lock_svgrepo_com
        }

        unlockedIconsGrid.adapter = ImageAdapter(this, iconsToShow)
        unlockedIconsGrid.setOnItemClickListener { _, _, position, _ ->
            if (position <= unlockedCount) {
                sharedPreferences.edit()
                    .putInt("selectedProfileImage", iconImages[position])
                    .apply()
                Toast.makeText(this, "Icona del profilo aggiornata!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Icona ancora bloccata!", Toast.LENGTH_SHORT).show()
            }
        }

        // Pulsante indietro
        val btnBack = findViewById<ImageButton>(R.id.btnBackGamification)
        btnBack.setOnClickListener {
            finish()  // oppure usa startActivity(...) per forzare il ritorno alla home
        }
    }

    private fun getBadgeImage(level: Int): Int {
        return when (level) {
            0 -> R.drawable.badge1
            1 -> R.drawable.badge2
            2 -> R.drawable.badge3
            else -> R.drawable.badge_max
        }
    }

    class ImageAdapter(
        private val context: GamificationActivity,
        private val images: List<Int>
    ) : BaseAdapter() {

        override fun getCount() = images.size
        override fun getItem(position: Int) = images[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: android.view.View?, parent: android.view.ViewGroup?): android.view.View {
            val imageView = ImageView(context)
            imageView.setImageResource(images[position])
            imageView.layoutParams = AbsListView.LayoutParams(200, 200)
            imageView.scaleType = ImageView.ScaleType.CENTER_CROP
            return imageView
        }
    }

}