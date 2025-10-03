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

data class AssignedActivityUI(
    val title: String,
    val description: String?,
    val start: Date?
)

class AssignedActivitiesActivity : AppCompatActivity() {

    private val db by lazy { FirebaseFirestore.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }

    private lateinit var recycler: RecyclerView
    private lateinit var emptyView: TextView
    private lateinit var adapter: AssignedActivitiesAdapter
    private var targetEmail: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_assigned_activities)

        targetEmail = intent.getStringExtra("targetEmail")
            ?: intent.getStringExtra("email")
                    ?: auth.currentUser?.email

        findViewById<ImageButton>(R.id.btnBackAssigned).setOnClickListener { finish() }

        recycler = findViewById(R.id.recyclerViewAssigned)
        emptyView = findViewById(R.id.tvEmptyAssigned)

        adapter = AssignedActivitiesAdapter()
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        loadAssignedActivities()
    }

    private fun loadAssignedActivities() {
        val email = targetEmail ?: return

        db.collection("activities")
            .whereEqualTo("userId", email)
            .whereEqualTo("isCompleted", false)
            .get()
            .addOnSuccessListener { qs ->
                val list = qs.documents.map { d ->
                    AssignedActivityUI(
                        title = d.getString("title") ?: "(Senza titolo)",
                        description = d.getString("description"),
                        start = d.readDateSmartSafe("startTime")
                    )
                }.sortedByDescending { it.start ?: Date(0) }

                adapter.submitList(list)
                emptyView.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            }
    }
}

/* stesso parser dell’altra activity */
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