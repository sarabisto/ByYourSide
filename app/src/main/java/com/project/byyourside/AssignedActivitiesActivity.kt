package com.project.byyourside

import android.app.AlertDialog
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.*
import java.util.TimeZone

// ▼ Aggiungo solo id e (opzionali) campi commento/immagine
data class AssignedActivityUI(
    val id: String,
    val title: String,
    val description: String?,
    val start: Date?,
    val caregiverComment: String? = null,
    val caregiverCommentImageUrl: String? = null
)

class AssignedActivitiesActivity : AppCompatActivity() {

    private val db by lazy { FirebaseFirestore.getInstance() }
    private val storage by lazy { FirebaseStorage.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }

    private lateinit var recycler: RecyclerView
    private lateinit var emptyView: TextView
    private lateinit var adapter: AssignedActivitiesAdapter
    private var targetEmail: String? = null

    // stato per il picker nel dialog
    private var pendingCommentImageUri: Uri? = null
    private var ivPreviewRef: ImageView? = null

    private val imagePicker = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        pendingCommentImageUri = uri
        if (uri != null) {
            ivPreviewRef?.let {
                it.setImageURI(uri)
                it.visibility = View.VISIBLE
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_assigned_activities)

        targetEmail = intent.getStringExtra("targetEmail")
            ?: intent.getStringExtra("email")
                    ?: auth.currentUser?.email

        findViewById<ImageButton>(R.id.btnBackAssigned).setOnClickListener { finish() }

        recycler = findViewById(R.id.recyclerViewAssigned)
        emptyView = findViewById(R.id.tvEmptyAssigned)

        adapter = AssignedActivitiesAdapter { selectedActivity ->
            showCommentDialog(selectedActivity)
        }
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        // Click sulle card senza toccare l’adapter
        recycler.addOnChildAttachStateChangeListener(object :
            RecyclerView.OnChildAttachStateChangeListener {
            override fun onChildViewAttachedToWindow(view: View) {
                view.setOnClickListener {
                    val pos = recycler.getChildAdapterPosition(view)
                    val item = adapter.currentList.getOrNull(pos) ?: return@setOnClickListener
                    showCommentDialog(item)
                }
            }
            override fun onChildViewDetachedFromWindow(view: View) {
                view.setOnClickListener(null)
            }
        })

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
                        id = d.id,
                        title = d.getString("title") ?: "(Senza titolo)",
                        description = d.getString("description"),
                        start = d.readDateSmartSafe("startTime"),
                        caregiverComment = d.getString("caregiverComment"),
                        caregiverCommentImageUrl = d.getString("caregiverCommentImageUrl")
                    )
                }.sortedByDescending { it.start ?: Date(0) }

                adapter.submitList(list)
                emptyView.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            }
    }

    // === Dialogo: commento (obbligatorio) + immagine (opzionale) ===
    private fun showCommentDialog(item: AssignedActivityUI) {
        pendingCommentImageUri = null
        ivPreviewRef = null

        val v = LayoutInflater.from(this).inflate(R.layout.dialog_comment_activity, null)
        val tvTitle = v.findViewById<TextView>(R.id.tvActivityTitle)
        val etComment = v.findViewById<EditText>(R.id.etComment)
        val btnPickImg = v.findViewById<Button>(R.id.btnPickImage)
        val ivPreview = v.findViewById<ImageView>(R.id.ivPreview)
        val btnSubmit = v.findViewById<Button>(R.id.btnSubmit)

        tvTitle.text = item.title
        etComment.setText(item.caregiverComment ?: "")
        ivPreview.visibility = View.GONE
        ivPreviewRef = ivPreview

        btnPickImg.setOnClickListener { imagePicker.launch("image/*") }

        val dialog = AlertDialog.Builder(this).setView(v).create()

        btnSubmit.setOnClickListener {
            val comment = etComment.text?.toString()?.trim().orEmpty()
            if (comment.isEmpty()) {
                Toast.makeText(this, "Inserisci un commento.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val uri = pendingCommentImageUri
            if (uri == null) {
                saveCommentOnly(item.id, comment) {
                    if (it) {
                        dialog.dismiss()
                        loadAssignedActivities()
                    }
                }
            } else {
                uploadImageAndSaveComment(item.id, comment, uri) {
                    if (it) {
                        dialog.dismiss()
                        loadAssignedActivities()
                    }
                }
            }
        }

        dialog.show()
    }

    private fun saveCommentOnly(
        activityId: String,
        comment: String,
        onDone: (Boolean) -> Unit
    ) {
        val updates = hashMapOf<String, Any>(
            "caregiverComment" to comment,
            "caregiverId" to (auth.currentUser?.email ?: ""),
            "caregiverLastFeedbackAt" to System.currentTimeMillis(),
            "caregiverLastFeedbackBy" to (auth.currentUser?.email ?: "")
        )

        db.collection("activities").document(activityId)
            .update(updates)
            .addOnSuccessListener {
                Toast.makeText(this, "Commento salvato.", Toast.LENGTH_SHORT).show()
                notifyActivityCommentToUser(activityId, comment)   // <— AGGIUNTO
                onDone(true)
            }
            .addOnFailureListener {
                Toast.makeText(this, "Errore salvataggio commento.", Toast.LENGTH_SHORT).show()
                onDone(false)
            }
    }

    private fun uploadImageAndSaveComment(
        activityId: String,
        comment: String,
        uri: Uri,
        onDone: (Boolean) -> Unit
    ) {
        val ref = storage.reference.child("comments_images/${UUID.randomUUID()}.jpg")
        ref.putFile(uri)
            .continueWithTask { task ->
                if (!task.isSuccessful) throw task.exception ?: Exception("Upload fallito")
                ref.downloadUrl
            }
            .addOnSuccessListener { download ->
                val updates = hashMapOf<String, Any>(
                    "caregiverComment" to comment,
                    "caregiverCommentImageUrl" to download.toString(),
                    "caregiverId" to (auth.currentUser?.email ?: ""),
                    "caregiverLastFeedbackAt" to System.currentTimeMillis(),
                    "caregiverLastFeedbackBy" to (auth.currentUser?.email ?: "")
                )
                db.collection("activities").document(activityId)
                    .update(updates)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Commento salvato.", Toast.LENGTH_SHORT).show()
                        notifyActivityCommentToUser(activityId, comment)   // <— AGGIUNTO
                        onDone(true)
                    }
                    .addOnFailureListener {
                        Toast.makeText(this, "Errore salvataggio.", Toast.LENGTH_SHORT).show()
                        onDone(false)
                    }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Upload immagine fallito.", Toast.LENGTH_SHORT).show()
                onDone(false)
            }
    }
    /** Crea una notifica per l’UTENTE quando il caregiver commenta l’ATTIVITÀ */
    private fun notifyActivityCommentToUser(activityId: String, caregiverComment: String) {
        val me = auth.currentUser?.email ?: return

        db.collection("activities").document(activityId).get()
            .addOnSuccessListener { act ->
                val caregiverId = act.getString("caregiverId")
                val userId = act.getString("userId") ?: return@addOnSuccessListener
                val title = act.getString("title") ?: "Attività"

                // Notifica solo se chi sta scrivendo è il caregiver assegnato a quell’attività
                if (me == caregiverId) {
                    val preview = if (caregiverComment.length > 80)
                        caregiverComment.take(80) + "…" else caregiverComment

                    val notification = hashMapOf(
                        "userId" to userId,
                        "title" to "Nuovo commento del caregiver",
                        "body"  to "Attività: $title\n$preview",
                        "type"  to "activity_comment_from_caregiver",
                        "activityId" to activityId,
                        "read" to false,
                        "timestamp" to Timestamp.now()
                    )
                    db.collection("notifications").add(notification)
                }
            }
    }
}


/* Parser data identico a prima */
private fun DocumentSnapshot.readDateSmartSafe(field: String): Date? {
    val raw = this.get(field) ?: return null
    return when (raw) {
        is Timestamp -> raw.toDate()
        is Date -> raw
        is Number -> Date(raw.toLong())
        is Map<*, *> -> {
            val s = raw["seconds"]; val n = raw["nanoseconds"] ?: raw["nanos"]
            if (s is Number)
                Date(s.toLong() * 1000L + (if (n is Number) n.toLong() else 0L) / 1_000_000L)
            else null
        }
        is String -> {
            val str = raw.trim(); if (str.isEmpty()) return null
            val iso = arrayOf(
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'","yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX","yyyy-MM-dd'T'HH:mm:ssXXX",
                "yyyy-MM-dd HH:mm:ss","yyyy-MM-dd"
            )
            for (p in iso) {
                try {
                    return SimpleDateFormat(p, Locale.getDefault()).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }.parse(str)
                } catch (_: ParseException) {}
            }
            try { return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).parse(str) } catch (_: ParseException) {}
            try { return SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).parse(str) } catch (_: ParseException) {}
            null
        }
        else -> null
    }

}