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
            val (subtaskId, _) = subtasks[pos]
            val comment = et.text?.toString()?.trim().orEmpty()
            if (comment.isEmpty()) {
                Toast.makeText(ctx, "Scrivi un commento.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val uri = pickedUri
            if (uri == null) {
                saveComment(subtaskId, comment, null)
            } else {
                val ref = storage.reference.child("comments_images/${UUID.randomUUID()}.jpg")
                ref.putFile(uri)
                    .continueWithTask { t ->
                        if (!t.isSuccessful) throw t.exception ?: Exception("Upload fallito")
                        ref.downloadUrl
                    }
                    .addOnSuccessListener { url ->
                        saveComment(subtaskId, comment, url.toString())
                    }
                    .addOnFailureListener {
                        Toast.makeText(ctx, "Upload immagine fallito.", Toast.LENGTH_SHORT).show()
                    }
            }
        }

        return AlertDialog.Builder(ctx)
            .setTitle(getString(R.string.commenta))
            .setView(v)
            .setNegativeButton(android.R.string.cancel, null)
            .create()
    }

    private fun saveComment(subtaskId: String, comment: String, imageUrl: String?) {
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
                dismiss()
            }
            .addOnFailureListener {
                Toast.makeText(requireContext(), "Errore salvataggio", Toast.LENGTH_SHORT).show()
            }
    }
}