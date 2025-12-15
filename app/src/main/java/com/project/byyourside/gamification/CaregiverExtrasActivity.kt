package com.project.byyourside.gamification

import android.os.Bundle
import android.view.View
import android.widget.GridView
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import com.project.byyourside.R
import com.squareup.picasso.Picasso

class CaregiverExtrasActivity : AppCompatActivity() {

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private val storage by lazy { FirebaseStorage.getInstance().reference.child("profileImages") }

    private lateinit var grid: GridView
    private lateinit var progress: ProgressBar

    // Le chiavi da salvare in Firestore (devono corrispondere ai nomi file in Storage)
    private val iconKeys = listOf(
        "caregiver_icon1","caregiver_icon2","caregiver_icon3",
        "caregiver_icon4","caregiver_icon5","caregiver_icon6",
        "caregiver_icon7","caregiver_icon8","caregiver_icon9"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_caregiver_extras)

        grid = findViewById(R.id.gridIcons)
        progress = findViewById(R.id.progress)
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        // Safety: se non è caregiver, chiudi
        val email = auth.currentUser?.email ?: run { finish(); return }
        db.collection("users").whereEqualTo("email", email).limit(1).get()
            .addOnSuccessListener { qs ->
                val type = qs.documents.firstOrNull()?.getString("userType") ?: ""
                if (type == "User") { finish(); return@addOnSuccessListener }
                loadIcons()
            }
            .addOnFailureListener { finish() }
    }

    private fun loadIcons() {
        progress.visibility = View.VISIBLE
        // Prende gli URL delle 9 icone in Storage: profileImages/caregiver_iconX.png (o .jpg)
        val urls = mutableListOf<Pair<String, String>>() // (key, url)
        fun fetchForExt(idx: Int, ext: String, onDone: () -> Unit) {
            val key = iconKeys[idx]
            storage.child("$key.$ext").downloadUrl
                .addOnSuccessListener { uri ->
                    urls.add(key to uri.toString())
                    onDone()
                }
                .addOnFailureListener { onDone() }
        }

        var completed = 0
        val total = iconKeys.size
        repeat(total) { i ->
            // prova png poi jpg
            fetchForExt(i, "png") {
                if (!urls.any { it.first == iconKeys[i] }) {
                    fetchForExt(i, "jpg") {
                        completed++
                        if (completed == total) onAllFetched(urls)
                    }
                } else {
                    completed++
                    if (completed == total) onAllFetched(urls)
                }
            }
        }
    }

    private fun onAllFetched(urls: List<Pair<String, String>>) {
        progress.visibility = View.GONE

        // Ordina per key (user_icon1..9) e mostra
        val sorted = iconKeys.mapNotNull { key -> urls.find { it.first == key } }
        val adapter = CaregiverIconsAdapter(this, sorted.map { it.second })
        grid.adapter = adapter

        grid.setOnItemClickListener { _, _, position, _ ->
            val key = iconKeys[position]
            val email = auth.currentUser?.email ?: return@setOnItemClickListener
            db.collection("users").whereEqualTo("email", email).limit(1).get()
                .addOnSuccessListener { qs ->
                    val doc = qs.documents.firstOrNull() ?: return@addOnSuccessListener
                    doc.reference.set(mapOf("profileImageKey" to key), SetOptions.merge())
                        .addOnSuccessListener { Toast.makeText(this, getString(R.string.saving_ok), Toast.LENGTH_SHORT).show() }
                        .addOnFailureListener { Toast.makeText(this, getString(R.string.saving_error), Toast.LENGTH_SHORT).show() }
                }
        }
    }

    // Adapter molto semplice che usa Picasso sugli URL
    class CaregiverIconsAdapter(
        private val act: CaregiverExtrasActivity,
        private val urls: List<String>
    ) : android.widget.BaseAdapter() {
        override fun getCount() = urls.size
        override fun getItem(position: Int) = urls[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup?): View {
            val iv = convertView as? android.widget.ImageView ?: android.widget.ImageView(act).apply {
                layoutParams = android.widget.AbsListView.LayoutParams(220, 220)
                scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            }
            Picasso.get().load(urls[position]).into(iv)
            return iv
        }
    }
}