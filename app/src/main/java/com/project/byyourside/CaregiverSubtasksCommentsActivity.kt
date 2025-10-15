package com.project.byyourside

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.util.UUID

class CaregiverSubtasksCommentsActivity : AppCompatActivity() {

    private val db by lazy { FirebaseFirestore.getInstance() }
    private val storage by lazy { FirebaseStorage.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }

    private lateinit var adapter: SubtasksCommentsAdapter
    private var pendingUri: Uri? = null
    private var previewRef: ImageView? = null

    private val imagePicker = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        pendingUri = uri
        uri?.let { previewRef?.apply { setImageURI(it); visibility = View.VISIBLE } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_caregiver_subtasks)

        val activityId = intent.getStringExtra("activityId") ?: run {
            finish()
            return
        }
        val activityTitle = intent.getStringExtra("activityTitle") ?: "Sotto-attività"

        findViewById<TextView>(R.id.tvToolbarTitle).text = activityTitle
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        val rv = findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvSubtasks)
        val tvEmpty = findViewById<TextView>(R.id.tvEmpty)

        adapter = SubtasksCommentsAdapter(
            onCommentClick = { showCommentDialog(activityId, it) },
            onViewCommentClick = { showViewCommentDialog(it) },
            onViewImageClick = { url ->
                val i = Intent(this, FullscreenImageActivity::class.java)
                i.putExtra("imageUrl", url)
                startActivity(i)
            }
        )
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        loadSubtasks(activityId) { empty ->
            tvEmpty.visibility = if (empty) View.VISIBLE else View.GONE
        }
    }

    private fun loadSubtasks(activityId: String, onEmpty: (Boolean) -> Unit) {
        db.collection("subtasks")
            .whereEqualTo("activityId", activityId)
            .get()
            .addOnSuccessListener { qs ->
                val list = qs.documents.map { d ->
                    SubtaskUI(
                        id = d.id,
                        title = d.getString("description") ?: "",
                        isCompleted = d.getBoolean("isCompleted") ?: false,
                        imageUrl = d.getString("imageUrl"),
                        caregiverComment = d.getString("caregiverComment"),
                        caregiverCommentImageUrl = d.getString("caregiverCommentImageUrl"),
                        userComment = d.getString("userComment"),
                        userCommentImageUrl = d.getString("userCommentImageUrl")
                    )
                }
                adapter.submitList(list)
                onEmpty(list.isEmpty())
            }
    }

    /** Dialog per INSERIRE/MODIFICARE commento + immagine opzionale */
    private fun showCommentDialog(activityId: String, sub: SubtaskUI) {
        pendingUri = null
        val v = LayoutInflater.from(this).inflate(R.layout.dialog_subtask_comment, null)
        val tvTitle = v.findViewById<TextView>(R.id.tvDialogTitle)
        val etComment = v.findViewById<EditText>(R.id.etDialogComment)
        val ivPreview = v.findViewById<ImageView>(R.id.ivDialogPreview)
        val btnPick = v.findViewById<Button>(R.id.btnDialogPickImage)
        val btnSubmit = v.findViewById<Button>(R.id.btnDialogSubmit)

        // Sezione “commento utente”
        val userSection = v.findViewById<View>(R.id.layoutUserCommentSection)
        val tvUserBody = v.findViewById<TextView>(R.id.tvUserCommentBody)
        val btnOpenUserImage = v.findViewById<Button>(R.id.btnOpenUserImage)

        val uText = sub.userComment
        val uImg = sub.userCommentImageUrl

        if (!uText.isNullOrBlank() || !uImg.isNullOrBlank()) {
            userSection.visibility = View.VISIBLE
            tvUserBody.text = uText.orEmpty()
            if (!uImg.isNullOrBlank()) {
                btnOpenUserImage.visibility = View.VISIBLE
                btnOpenUserImage.setOnClickListener {
                    val i = Intent(this, FullscreenImageActivity::class.java)
                    i.putExtra("imageUrl", uImg)
                    startActivity(i)
                }
            } else {
                btnOpenUserImage.visibility = View.GONE
            }
        } else {
            userSection.visibility = View.GONE
        }

        // Dati caregiver
        tvTitle.text = sub.title
        etComment.setText(sub.caregiverComment ?: "")
        ivPreview.visibility = View.GONE
        previewRef = ivPreview

        btnPick.setOnClickListener { imagePicker.launch("image/*") }

        val dialog = AlertDialog.Builder(this).setView(v).create()

        btnSubmit.setOnClickListener {
            val comment = etComment.text?.toString()?.trim().orEmpty()
            if (comment.isEmpty()) {
                Toast.makeText(this, R.string.caregiver_review_hint, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val uri = pendingUri
            if (uri == null) {
                saveSubtaskComment(sub.id, comment, null) {
                    // notifica all’utente
                    addNotificationToUser(activityId, sub.id, sub.title)
                    dialog.dismiss()
                    loadSubtasks(activityId) { }
                }
            } else {
                uploadCommentImage(uri) { url ->
                    saveSubtaskComment(sub.id, comment, url) {
                        // notifica all’utente
                        addNotificationToUser(activityId, sub.id, sub.title)
                        dialog.dismiss()
                        loadSubtasks(activityId) { }
                    }
                }
            }
        }

        dialog.show()
    }

    /** Dialog di sola LETTURA del commento esistente */
    private fun showViewCommentDialog(sub: SubtaskUI) {
        val v = layoutInflater.inflate(R.layout.dialog_view_comment, null)
        v.findViewById<TextView>(R.id.tvDialogTitle).text = getString(R.string.comment)
        v.findViewById<TextView>(R.id.tvDialogComment).text =
            if (!sub.caregiverComment.isNullOrBlank()) sub.caregiverComment
            else getString(R.string.no_comment_available)

        val btn = v.findViewById<Button>(R.id.btnOpenImage)
        val url = sub.caregiverCommentImageUrl
        if (url.isNullOrBlank()) btn.visibility = View.GONE else {
            btn.visibility = View.VISIBLE
            btn.setOnClickListener {
                val i = Intent(this, FullscreenImageActivity::class.java)
                i.putExtra("imageUrl", url)
                startActivity(i)
            }
        }

        AlertDialog.Builder(this)
            .setView(v)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun uploadCommentImage(uri: Uri, onOk: (String) -> Unit) {
        val ref = storage.reference.child("comments_images/${UUID.randomUUID()}.jpg")
        ref.putFile(uri).continueWithTask { t ->
            if (!t.isSuccessful) throw t.exception ?: Exception("Upload fallito")
            ref.downloadUrl
        }.addOnSuccessListener { onOk(it.toString()) }
            .addOnFailureListener {
                Toast.makeText(this, "Upload immagine fallito", Toast.LENGTH_SHORT).show()
            }
    }

    private fun saveSubtaskComment(
        subtaskId: String,
        comment: String,
        imageUrl: String?,
        onOk: () -> Unit
    ) {
        val updates = hashMapOf<String, Any>(
            "caregiverComment" to comment,
            "caregiverLastFeedbackAt" to System.currentTimeMillis(),
            "caregiverLastFeedbackBy" to (auth.currentUser?.email ?: "")
        )
        if (imageUrl != null) updates["caregiverCommentImageUrl"] = imageUrl

        db.collection("subtasks").document(subtaskId)
            .update(updates)
            .addOnSuccessListener {
                Toast.makeText(this, "Commento salvato", Toast.LENGTH_SHORT).show()
                onOk()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Errore salvataggio", Toast.LENGTH_SHORT).show()
            }
    }

    /** Crea una notifica per l’UTENTE (destinatario) quando il caregiver commenta una sotto-attività */
    private fun addNotificationToUser(activityId: String, subtaskId: String, subtaskTitle: String) {
        FirebaseFirestore.getInstance().collection("activities").document(activityId).get()
            .addOnSuccessListener { act ->
                val userId = act.getString("userId")
                if (userId.isNullOrBlank()) {
                    android.util.Log.e("Notifications", "userId mancante su activity $activityId")
                    return@addOnSuccessListener
                }

                val notification = hashMapOf(
                    "userId" to userId,
                    "title" to "Nuovo commento del caregiver",
                    "body" to "Sotto-attività: $subtaskTitle",
                    "type" to "subtask_comment_from_caregiver",
                    "activityId" to activityId,
                    "subtaskId" to subtaskId,
                    "read" to false,
                    "timestamp" to com.google.firebase.Timestamp.now()
                )

                FirebaseFirestore.getInstance().collection("notifications")
                    .add(notification)
                    .addOnSuccessListener {
                        android.util.Log.d("Notifications", "Caregiver→User notifica creata")
                    }
                    .addOnFailureListener {
                        android.util.Log.e("Notifications", "Errore notifica caregiver→user: ${it.message}")
                    }
            }
            .addOnFailureListener {
                android.util.Log.e("Notifications", "Errore get activity: ${it.message}")
            }
    }
}
