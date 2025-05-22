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
    private val iconImages = listOf(
        R.drawable.user_icon1,
        R.drawable.user_icon2,
        R.drawable.user_icon3,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_gamification)

        sharedPreferences = getSharedPreferences("UserProgress", MODE_PRIVATE)

        badgeImage = findViewById(R.id.badgeImage)
        badgeProgressText = findViewById(R.id.badgeProgressText)
        profileDaysText = findViewById(R.id.profileDaysText)
        unlockedIconsGrid = findViewById(R.id.unlockedIconsGrid)

        val completedActivities = sharedPreferences.getInt("completedActivities", 0)
        val consecutiveDays = sharedPreferences.getInt("consecutiveDays", 0)

        val badgeLevel = completedActivities / badgeThreshold
        val nextBadgeGoal = (badgeLevel + 1) * badgeThreshold
        badgeProgressText.text = "$completedActivities / $nextBadgeGoal attività"
        badgeImage.setImageResource(getBadgeImage(badgeLevel))

        profileDaysText.text = "$consecutiveDays / $profileThreshold giorni consecutivi"
        val unlockedCount = consecutiveDays / profileThreshold
        val iconsToShow = iconImages.mapIndexed { index, resId ->
            if (index <= unlockedCount) resId else R.drawable.lock_svgrepo_com
        }

        unlockedIconsGrid.adapter = ImageAdapter(this, iconsToShow)
        unlockedIconsGrid.setOnItemClickListener { _, _, position, _ ->
            if (position <= unlockedCount) {
                sharedPreferences.edit().putInt("selectedProfileImage", iconImages[position]).apply()
                Toast.makeText(this, "Icona del profilo aggiornata!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Icona ancora bloccata!", Toast.LENGTH_SHORT).show()
            }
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

    class ImageAdapter(private val context: GamificationActivity, private val images: List<Int>) :
        BaseAdapter() {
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