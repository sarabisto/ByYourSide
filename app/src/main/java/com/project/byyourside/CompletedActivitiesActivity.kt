package com.project.byyourside

import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

data class CompletedActivityUI(
    val title: String,
    val description: String?,
    val start: Date?,
    val end: Date?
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_completed_activities)

        findViewById<ImageButton>(R.id.btnBackCompleted).setOnClickListener { finish() }

        recycler = findViewById(R.id.recyclerViewCompleted)
        emptyView = findViewById(R.id.tvEmpty)

        adapter = CompletedActivitiesAdapter()
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        loadCompletedActivities()
    }

    private fun loadCompletedActivities() {
        val email = auth.currentUser?.email ?: return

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
                        end = doc.readDateSmartSafe("endTime")
                    )
                }

                val sorted = list.sortedWith(
                    compareByDescending<CompletedActivityUI> { it.end ?: Date(0) }
                )

                adapter.submitList(sorted)
                emptyView.visibility = if (sorted.isEmpty()) View.VISIBLE else View.GONE
            }
    }
}

/**
 * Parser ultra-tollerante per campi data:
 * - com.google.firebase.Timestamp
 * - java.util.Date
 * - Long (millis)
 * - Double (millis)
 * - String (ISO o "dd/MM/yyyy HH:mm" o "dd/MM/yyyy")
 * - Map { seconds: Number, nanoseconds: Number }
 * Qualsiasi altro tipo -> null. Nessuna eccezione.
 */
private fun DocumentSnapshot.readDateSmartSafe(field: String): Date? {
    val raw = this.get(field) ?: return null

    // Timestamp
    if (raw is Timestamp) return raw.toDate()

    // java.util.Date
    if (raw is Date) return raw

    // Numeri (millisecondi)
    if (raw is Number) {
        val ms = raw.toLong()
        return Date(ms)
    }

    // Map con seconds/nanoseconds (alcune serializzazioni custom)
    if (raw is Map<*, *>) {
        val secondsAny = raw["seconds"]
        val nanosAny = raw["nanoseconds"] ?: raw["nanos"]
        if (secondsAny is Number) {
            val seconds = secondsAny.toLong()
            val nanos = if (nanosAny is Number) nanosAny.toLong() else 0L
            val ms = seconds * 1000L + nanos / 1_000_000L
            return Date(ms)
        }
    }

    // Stringhe
    if (raw is String) {
        val s = raw.trim()
        if (s.isEmpty()) return null

        // Prova ISO comuni
        val isoPatterns = arrayOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (p in isoPatterns) {
            try {
                val f = SimpleDateFormat(p, Locale.getDefault())
                f.timeZone = TimeZone.getTimeZone("UTC")
                return f.parse(s)
            } catch (_: ParseException) {}
        }

        // Formati dell'app
        try {
            val f = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            return f.parse(s)
        } catch (_: ParseException) {}

        try {
            val f = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            return f.parse(s)
        } catch (_: ParseException) {}
    }

    // Tipo non supportato
    return null
}