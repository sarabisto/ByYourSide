package com.project.byyourside.ui.activities.detail

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.project.byyourside.R
import com.project.byyourside.adapter.subtasks.SubtaskTimeAdapter
import com.project.byyourside.util.TimeUtils

class ActivityDetailActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private lateinit var activityId: String

    companion object {
        private const val EXTRA_ID = "activityId"
        fun start(ctx: Context, activityId: String) {
            ctx.startActivity(Intent(ctx, ActivityDetailActivity::class.java).putExtra(EXTRA_ID, activityId))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_activity_detail)

        findViewById<ImageButton>(R.id.btnBackDetail).setOnClickListener { finish() }

        activityId = intent.getStringExtra(EXTRA_ID) ?: return

        val tvTitle = findViewById<TextView>(R.id.tvDetailTitle)
        val tvDuration = findViewById<TextView>(R.id.tvDetailDuration)
        val rv = findViewById<RecyclerView>(R.id.recyclerSubtasksTimes)
        val loader = findViewById<ProgressBar>(R.id.progress)

        rv.layoutManager = LinearLayoutManager(this)
        val adapter = SubtaskTimeAdapter()
        rv.adapter = adapter

        loader.visibility = View.VISIBLE

        // Header attività
        db.collection("activities").document(activityId).get()
            .addOnSuccessListener { d ->
                tvTitle.text = d.getString("title") ?: ""

                val durationMs = d.getLong("durationMs") ?: run {
                    val st = d.getTimestamp("startTime")
                    val et = d.getTimestamp("endTime")
                    if (st != null && et != null) durationBetween(st, et) else 0L
                }
                tvDuration.text = TimeUtils.formatDuration(durationMs)
            }

        // Sottattività con tempi
        db.collection("subtasks")
            .whereEqualTo("activityId", activityId)
            .get()
            .addOnSuccessListener { qs ->
                val rows = qs.documents.map { s ->
                    val title = s.getString("description") ?: ""
                    val st = s.getTimestamp("startTime")
                    val et = s.getTimestamp("endTime")
                    val dur = if (st != null && et != null) durationBetween(st, et) else 0L
                    SubtaskRow(title, dur)
                }
                adapter.submitList(rows)
                loader.visibility = View.GONE
            }
            .addOnFailureListener { loader.visibility = View.GONE }
    }

    data class SubtaskRow(val title: String, val durationMs: Long)

    private fun durationBetween(st: Timestamp, et: Timestamp): Long {
        return (et.seconds - st.seconds) * 1000L + ((et.nanoseconds - st.nanoseconds) / 1_000_000L)
    }
}