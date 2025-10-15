package com.project.byyourside

import android.app.AlertDialog
import android.app.Dialog
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.DialogFragment
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.util.UUID

class UserSubtaskCommentDialogFragment : DialogFragment() {

    companion object {
        fun newInstance(activityId: String): UserSubtaskCommentDialogFragment {
            val f = UserSubtaskCommentDialogFragment()
            f.arguments = Bundle().apply { putString("activityId", activityId) }
            return f
        }
    }

    private val db by lazy { FirebaseFirestore.getInstance() }
    private val storage by lazy { FirebaseStorage.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }

    // mapping Spinner -> (id, title)
    private val subtasks = mutableListOf<Pair<String, String>>()
    private var pickedUri: Uri? = null
    private var ivPreview: ImageView? = null

    private val imagePicker = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        pickedUri = uri
        if (uri != null) {
            ivPreview?.apply { setImageURI(uri); visibility = View.VISIBLE }
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val ctx = requireContext()
        val activityId = requireArguments().getString("activityId") ?: ""

        val v = LayoutInflater.from(ctx).inflate(R.layout.dialog_user_subtask_comment, null)
        val sp = v.findViewById<Spinner>(R.id.spSubtasks)
        val et = v.findViewById<EditText>(R.id.etUserComment)
        val btnPick = v.findViewById<Button>(R.id.btnPickImage)
        val btnSend = v.findViewById<Button>(R.id.btnSend)
        ivPreview = v.findViewById(R.id.ivPreview)

        // carica le sottoattività per il toggle
        db.collection("subtasks")
            .whereEqualTo("activityId", activityId)
            .get()
            .addOnSuccessListener { qs ->
                subtasks.clear()
                val titles = qs.documents.map { d ->
                    val id = d.id
                    val title = d.getString("description") ?: "(senza titolo)"
                    subtasks += id to title
                    title
                }
                sp.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, titles)
            }

        btnPick.setOnClickListener { imagePicker.launch("image/*") }

        btnSend.setOnClickListener {
            val pos = sp.selectedItemPosition
            if (pos !in subtasks.indices) {
                Toast.makeText(ctx, "Seleziona una sotto-attività.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val (subtaskId, subtaskTitle) = subtasks[pos]
            val comment = et.text?.toString()?.trim().orEmpty()
            if (comment.isEmpty()) {
                Toast.makeText(ctx, "Scrivi un commento.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val uri = pickedUri
            if (uri == null) {
                saveComment(activityId, subtaskId, subtaskTitle, comment, null)
            } else {
                val ref = storage.reference.child("comments_images/${UUID.randomUUID()}.jpg")
                ref.putFile(uri)
                    .continueWithTask { t ->
                        if (!t.isSuccessful) throw t.exception ?: Exception("Upload fallito")
                        ref.downloadUrl
                    }
                    .addOnSuccessListener { url ->
                        saveComment(activityId, subtaskId, subtaskTitle, comment, url.toString())
                    }
                    .addOnFailureListener {
                        Toast.makeText(ctx, "Upload immagine fallito.", Toast.LENGTH_SHORT).show()
                    }
            }
        }

        return AlertDialog.Builder(ctx)
            .setTitle(getString(R.string.commenta))
            .setView(v)
            .setNegativeButton("Chiudi", null) // <-- etichetta "Chiudi"
            .create()
    }

    private fun saveComment(
        activityId: String,
        subtaskId: String,
        subtaskTitle: String,
        comment: String,
        imageUrl: String?
    ) {
        val updates = hashMapOf<String, Any>(
            "userComment" to comment,
            "userCommentBy" to (auth.currentUser?.email ?: ""),
            "userCommentAt" to System.currentTimeMillis()
        )
        if (imageUrl != null) updates["userCommentImageUrl"] = imageUrl

        db.collection("subtasks").document(subtaskId)
            .update(updates)
            .addOnSuccessListener {
                Toast.makeText(requireContext(), "Commento inviato", Toast.LENGTH_SHORT).show()
                // 👉 dopo il salvataggio, crea la notifica per il caregiver
                addNotificationToCaregiver(activityId, subtaskTitle)
                dismiss()
            }
            .addOnFailureListener {
                Toast.makeText(requireContext(), "Errore salvataggio", Toast.LENGTH_SHORT).show()
            }
    }

    /** Crea la notifica per il caregiver proprietario di questa activity */
    private fun addNotificationToCaregiver(activityId: String, subtaskTitle: String) {
        db.collection("activities").document(activityId).get()
            .addOnSuccessListener { doc ->
                val caregiverEmail = doc.getString("caregiverId")
                val userEmail = auth.currentUser?.email ?: ""

                if (caregiverEmail.isNullOrBlank()) {
                    android.util.Log.e("Notifications", "CaregiverId mancante per activity $activityId")
                    return@addOnSuccessListener
                }

                val notification = hashMapOf(
                    "userId" to caregiverEmail, // <- destinatario: caregiver
                    "title" to "Nuovo commento utente",
                    "body" to "L'utente $userEmail ha commentato: \"$subtaskTitle\"",
                    "type" to "user_subtask_comment",
                    "activityId" to activityId,
                    "read" to false,
                    "timestamp" to Timestamp.now()
                )

                db.collection("notifications")
                    .add(notification)
                    .addOnSuccessListener {
                        android.util.Log.d("Notifications", "Notifica (user->caregiver) creata")
                    }
                    .addOnFailureListener { e ->
                        android.util.Log.e("Notifications", "Errore creazione notifica: ${e.message}")
                    }
            }
            .addOnFailureListener { e ->
                android.util.Log.e("Notifications", "Errore lettura activity: ${e.message}")
            }
    }
}