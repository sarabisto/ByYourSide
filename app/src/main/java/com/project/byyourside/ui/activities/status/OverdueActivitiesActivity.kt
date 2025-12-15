package com.project.byyourside.ui.activities.status

import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.project.byyourside.OverdueActivitiesAdapter
import com.project.byyourside.R
import java.text.SimpleDateFormat
import java.util.*

data class OverdueUI(
    val title: String,
    val description: String?,
    val scheduledDay: Date?   // solo la data (00:00)
)

class OverdueActivitiesActivity : AppCompatActivity() {

    private val db by lazy { FirebaseFirestore.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }

    private lateinit var recycler: RecyclerView
    private lateinit var emptyView: TextView
    private lateinit var adapter: OverdueActivitiesAdapter

    private val dayFmt = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_overdue_activities)

        findViewById<ImageButton>(R.id.btnBackOverdue).setOnClickListener { finish() }

        recycler = findViewById(R.id.recyclerOverdue)
        emptyView = findViewById(R.id.tvEmptyOverdue)

        adapter = OverdueActivitiesAdapter()
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        loadOverdue()
    }

    private fun loadOverdue() {
        // 1) PRIORITÀ all'email passata dall'Intent (targetEmail oppure email)
        val targetEmail = intent.getStringExtra("targetEmail")
            ?: intent.getStringExtra("email")
            ?: auth.currentUser?.email
            ?: return  // se proprio non c'è, esco

        // 2) Oggi alle 00:00
        val todayZero = dayFmt.parse(dayFmt.format(Date()))!!

        db.collection("activities")
            .whereEqualTo("userId", targetEmail)
            .whereEqualTo("isCompleted", false)
            .get()
            .addOnSuccessListener { qs ->
                val items = qs.documents.mapNotNull { d ->
                    val dateStr = d.getString("scheduledDate") ?: return@mapNotNull null
                    val scheduled = try { dayFmt.parse(dateStr) } catch (_: Exception) { null }

                    // Consideriamo solo le attività con data schedulata precedente a oggi
                    if (scheduled != null && scheduled.before(todayZero)) {
                        OverdueUI(
                            title = d.getString("title") ?: getString(R.string.untitled_activity),
                            description = d.getString("description"),
                            scheduledDay = scheduled
                        )
                    } else null
                }.sortedByDescending { it.scheduledDay }

                adapter.submitList(items)
                emptyView.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            }
    }
}