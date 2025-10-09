package com.project.byyourside

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.max

data class CompletedActivityUI(
    val title: String,
    val description: String?,
    val start: Date?,
    val end: Date?,

    // 🔹 AGGIUNTE MINIME
    val id: String? = null,
    val caregiverRating: Double? = null,
    val caregiverComment: String? = null
) {
    val durationMillis: Long?
        get() = if (start != null && end != null) max(0L, end.time - start.time) else null
}

class CompletedActivitiesActivity : AppCompatActivity() {

    private val db by lazy { FirebaseFirestore.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }

    private lateinit var recycler: RecyclerView
    private lateinit var emptyView: TextView
    private lateinit var adapter: CompletedActivitiesAdapter
    private var targetEmail: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_completed_activities)

        targetEmail = intent.getStringExtra("targetEmail")
            ?: intent.getStringExtra("email")
                    ?: auth.currentUser?.email

        findViewById<ImageButton>(R.id.btnBackCompleted).setOnClickListener { finish() }

        recycler = findViewById(R.id.recyclerViewCompleted)
        emptyView = findViewById(R.id.tvEmpty)

        // 🔹 passo il callback che apre il dialog di rating/commento
        adapter = CompletedActivitiesAdapter(onRateClick = { item -> showRateDialog(item) })
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        loadCompletedActivities()
    }

    private fun loadCompletedActivities() {
        val email = targetEmail ?: return

        db.collection("activities")
            .whereEqualTo("userId", email)
            .whereEqualTo("isCompleted", true)
            .get()
            .addOnSuccessListener { qs ->
                val list = qs.documents.map { doc ->
                    CompletedActivityUI(
                        title = doc.getString("title") ?: "(Senza titolo)",
                        description = doc.getString("description"),
                        start = doc.readDateSmartSafe("startTime"),
                        end = doc.readDateSmartSafe("endTime"),

                        // 🔹 popoliamo id e (se presenti) rating/commento
                        id = doc.id,
                        caregiverRating = doc.getDouble("caregiverRating"),
                        caregiverComment = doc.getString("caregiverComment")
                    )
                }.sortedByDescending { it.end ?: Date(0) }

                adapter.submitList(list)
                emptyView.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            }
    }

    // 🔹 Dialog semplice per rating/commento -> update dei campi nel documento activity
    private fun showRateDialog(item: CompletedActivityUI) {
        if (item.id.isNullOrBlank()) {
            Toast.makeText(this, "Attività senza id, impossibile valutare.", Toast.LENGTH_SHORT).show()
            return
        }

        val v = LayoutInflater.from(this).inflate(R.layout.dialog_rate_activity, null)
        val tvTitle = v.findViewById<TextView>(R.id.tvActivityTitle)
        val ratingBar = v.findViewById<RatingBar>(R.id.ratingBar)
        val etComment = v.findViewById<EditText>(R.id.etComment)
        val btnSubmit = v.findViewById<Button>(R.id.btnSubmit)

        tvTitle.text = "Valuta: ${item.title}"
        ratingBar.rating = (item.caregiverRating ?: 0.0).toFloat()
        etComment.setText(item.caregiverComment ?: "")

        val dialog = AlertDialog.Builder(this).setView(v).create()

        btnSubmit.setOnClickListener {
            val rating = ratingBar.rating.toDouble()
            val comment = etComment.text?.toString()?.trim().orEmpty()

            val update = mapOf(
                "caregiverRating" to rating,
                "caregiverComment" to comment,
                "caregiverLastFeedbackAt" to System.currentTimeMillis(),
                "caregiverLastFeedbackBy" to (auth.currentUser?.email ?: "")
            )

            db.collection("activities").document(item.id)
                .update(update)
                .addOnSuccessListener {
                    Toast.makeText(this, "Valutazione salvata.", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                    loadCompletedActivities() // ricarico per riflettere le modifiche
                }
                .addOnFailureListener {
                    Toast.makeText(this, "Errore salvataggio.", Toast.LENGTH_SHORT).show()
                }
        }

        dialog.show()
    }
}

/* parser date tollerante — invariato */
private fun DocumentSnapshot.readDateSmartSafe(field: String): Date? {
    val raw = this.get(field) ?: return null
    when (raw) {
        is Timestamp -> return raw.toDate()
        is Date -> return raw
        is Number -> return Date(raw.toLong())
        is Map<*, *> -> {
            val s = raw["seconds"]; val n = raw["nanoseconds"] ?: raw["nanos"]
            if (s is Number) return Date(s.toLong() * 1000L + (if (n is Number) n.toLong() else 0L) / 1_000_000L)
        }
        is String -> {
            val str = raw.trim(); if (str.isEmpty()) return null
            val iso = arrayOf(
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'","yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX","yyyy-MM-dd'T'HH:mm:ssXXX",
                "yyyy-MM-dd HH:mm:ss","yyyy-MM-dd"
            )
            for (p in iso) try {
                return SimpleDateFormat(p, Locale.getDefault()).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(str)
            } catch (_: ParseException) {}
            try { return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).parse(str) } catch (_: ParseException) {}
            try { return SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).parse(str) } catch (_: ParseException) {}
        }
    }
    return null
}