package com.project.byyourside

import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.io.File

class SubtaskDialogActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var imageFullscreen: ImageView
    private lateinit var closeBtn: ImageView

    private val storage = FirebaseStorage.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dialog_subtasks)

        recyclerView = findViewById(R.id.subtaskRecyclerView)
        imageFullscreen = findViewById(R.id.fullscreenImage)
        closeBtn = findViewById(R.id.closeDialog)

        val activityId = intent.getStringExtra("activityId")
        if (activityId != null) loadSubtasks(activityId)

        closeBtn.setOnClickListener { finish() }
        imageFullscreen.setOnClickListener {
            imageFullscreen.visibility = View.GONE
        }
    }

    private fun loadSubtasks(activityId: String) {
        FirebaseFirestore.getInstance()
            .collection("subtasks")
            .whereEqualTo("activityId", activityId)
            .get()
            .addOnSuccessListener { result ->
                val subtasks = result.map { it.data }
                recyclerView.layoutManager = LinearLayoutManager(this)
                recyclerView.adapter = SubtaskAdapter(subtasks) { imageUrl ->
                    if (!imageUrl.isNullOrEmpty()) {
                        val tempFile = File.createTempFile("img", ".jpg")
                        storage.getReferenceFromUrl(imageUrl).getFile(tempFile)
                            .addOnSuccessListener {
                                val bitmap = BitmapFactory.decodeFile(tempFile.absolutePath)
                                imageFullscreen.setImageBitmap(bitmap)
                                imageFullscreen.visibility = View.VISIBLE
                            }
                    }
                }
            }
    }
}