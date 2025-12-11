package com.project.byyourside

import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore

class CaregiverSubtasksActivity : AppCompatActivity() {

    private val db by lazy { FirebaseFirestore.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_caregiver_subtasks)

        val title = intent.getStringExtra("activityTitle") ?: getString(R.string.subtasks_default_title)
        val activityId = intent.getStringExtra("activityId") ?: return

        findViewById<TextView>(R.id.tvToolbarTitle).text = title
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        val rv = findViewById<RecyclerView>(R.id.rvSubtasks)
        rv.layoutManager = LinearLayoutManager(this)
        val adapter = ReadonlySubtaskAdapter()
        rv.adapter = adapter

        db.collection("subtasks")
            .whereEqualTo("activityId", activityId)
            .get()
            .addOnSuccessListener { qs ->
                val rows = qs.map { d ->
                    SubActivity(
                        id = d.id,
                        title = d.getString("description") ?: "",
                        isCompleted = d.getBoolean("isCompleted") ?: false,
                        imageUrl = d.getString("imageUrl"),
                        requireLocation = d.getBoolean("requireLocation") ?: false
                    )
                }
                adapter.submitList(rows)
                findViewById<View>(R.id.tvEmpty).visibility =
                    if (rows.isEmpty()) View.VISIBLE else View.GONE
            }
    }
}