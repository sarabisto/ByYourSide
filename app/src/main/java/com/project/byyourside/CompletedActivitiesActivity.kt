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
    val id: String? = null,
    val caregiverRating: Double? = null,
    val caregiverComment: String? = null,
    val caregiverId: String? = null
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

        // Se sono io il caregiver assegnato -> posso modificare, altrimenti sola lettura
        adapter = CompletedActivitiesAdapter(onRateClick = { item ->
            val me = auth.currentUser?.email
            val isAssignedCaregiver = (me != null && me == item.caregiverId)
            val hasFeedback = (item.caregiverComment?.isNotBlank() == true) || (item.caregiverRating != null)

            when {
                isAssignedCaregiver -> {
                    // Caregiver assegnato: può inserire o modificare feedback
                    showRateDialog(item)
                }
                hasFeedback -> {
                    // Utente (o caregiver diverso) ma c'è già un feedback: sola lettura
                    showReadOnlyDialog(item)
                }
                else -> {
                    // Utente (o caregiver diverso) e non c'è feedback: non fare nulla
                    // (volutamente nessun dialog / toast)
                }
            }
        })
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
                        id = doc.id,
                        caregiverRating = doc.getDouble("caregiverRating"),
                        caregiverComment = doc.getString("caregiverComment"),
                        caregiverId = doc.getString("caregiverId") // <-- AGGIUNTO
                    )
                }.sortedByDescending { it.end ?: Date(0) }

                adapter.submitList(list)
                emptyView.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            }
    }

    private fun showRateDialog(item: CompletedActivityUI) {
        if (item.id.isNullOrBlank()) {
            Toast.makeText(this, getString(R.string.caregiver_review_error_generic), Toast.LENGTH_SHORT).show()
            return
        }

        val v = LayoutInflater.from(this).inflate(R.layout.dialog_rate_activity, null)
        val tvTitle = v.findViewById<TextView>(R.id.tvActivityTitle)
        val ratingBar = v.findViewById<RatingBar>(R.id.ratingBar)
        val etComment = v.findViewById<EditText>(R.id.etComment)
        val btnSubmit = v.findViewById<Button>(R.id.btnSubmit)

        tvTitle.text = getString(R.string.caregiver_review_title) + ": ${item.title}"
        ratingBar.rating = (item.caregiverRating ?: 0.0).toFloat()
        etComment.setText(item.caregiverComment ?: "")

        val dialog = AlertDialog.Builder(this).setView(v).create()

        btnSubmit.setOnClickListener {
            val rating = ratingBar.rating.toDouble()
            val comment = etComment.text?.toString()?.trim().orEmpty()

            // Obbligatori entrambi
            if (rating == 0.0 || comment.isBlank()) {
                Toast.makeText(this, getString(R.string.caregiver_review_error), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val update = mapOf(
                "caregiverRating" to rating,
                "caregiverComment" to comment,
                "caregiverLastFeedbackAt" to System.currentTimeMillis(),
                "caregiverLastFeedbackBy" to (auth.currentUser?.email ?: "")
            )

            db.collection("activities").document(item.id!!)
                .update(update)
                .addOnSuccessListener {
                    Toast.makeText(this, getString(R.string.caregiver_review_saved), Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                    loadCompletedActivities()
                }
                .addOnFailureListener {
                    Toast.makeText(this, getString(R.string.caregiver_review_error_generic), Toast.LENGTH_SHORT).show()
                }
        }

        dialog.show()
    }

    // Dialog in sola lettura per utenti / caregiver non assegnati
    private fun showReadOnlyDialog(item: CompletedActivityUI) {
        val v = LayoutInflater.from(this).inflate(R.layout.dialog_rate_activity, null)
        val tvTitle = v.findViewById<TextView>(R.id.tvActivityTitle)
        val ratingBar = v.findViewById<RatingBar>(R.id.ratingBar)
        val etComment = v.findViewById<EditText>(R.id.etComment)
        val btnSubmit = v.findViewById<Button>(R.id.btnSubmit)

        tvTitle.text = getString(R.string.caregiver_review_title) + ": ${item.title}"
        ratingBar.rating = (item.caregiverRating ?: 0.0).toFloat()
        etComment.setText(item.caregiverComment ?: "")

        // disabilito input e nascondo azione
        ratingBar.isEnabled = false
        etComment.isEnabled = false
        btnSubmit.visibility = View.GONE

        AlertDialog.Builder(this)
            .setView(v)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }
}

/* Parser date tollerante (immutato) */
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
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX",
                "yyyy-MM-dd HH:mm:ss",
                "yyyy-MM-dd"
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