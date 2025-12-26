package com.project.byyourside.ui.subtasks

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.DialogInterface
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.storage.FirebaseStorage
import java.util.UUID
import com.google.firebase.firestore.FieldValue
import com.project.byyourside.R
import com.project.byyourside.adapter.subtasks.SubtaskAdapter
import com.project.byyourside.model.SubActivity
import com.project.byyourside.ui.activities.detail.FullscreenImageActivity

class SubtaskDialogFragment(
    private val activityId: String,
    private val isUser: Boolean,
    private val onSubtasksUpdated: () -> Unit
) : DialogFragment() {

    private val db by lazy { FirebaseFirestore.getInstance() }
    private val storage by lazy { FirebaseStorage.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }

    private var subtasksListener: ListenerRegistration? = null
    private lateinit var adapter: SubtaskAdapter
    private var currentSubtasks: List<SubActivity> = emptyList()

    private var pickedUri: Uri? = null
    private var previewRef: ImageView? = null

    private val imagePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        pickedUri = uri
        uri?.let { previewRef?.apply { setImageURI(it); visibility = View.VISIBLE } }
    }

    private val locationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        val fine = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarse = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        if (!fine && !coarse) {
            AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.location_permission_required_title))
                .setMessage(getString(R.string.location_permission_required_message))
                .setPositiveButton(android.R.string.ok, null).show()
        }
    }

    private val locationConfirmLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onSubtasksUpdated()
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val builder = AlertDialog.Builder(requireContext())
        val view = requireActivity().layoutInflater.inflate(R.layout.fragment_dialog_subtasks, null)

        val progressBar = view.findViewById<ProgressBar>(R.id.progressBar)
        val recyclerView = view.findViewById<RecyclerView>(R.id.subtaskRecyclerView)
        recyclerView.layoutManager = LinearLayoutManager(requireContext())

        // MODIFICATO: onSubtaskStatusChanged ora gestisce la logica di avanzamento gruppi
        adapter = SubtaskAdapter(
            requireContext(),
            onSubtaskStatusChanged = { subtask -> handleSubtaskCompletion(subtask) },
            requestLocationPermission = { requestLocationPermissions() },
            locationConfirmLauncher = locationConfirmLauncher,
            isUser = isUser,
            onCommentClick = { text, imageUrl -> showReadCommentDialog(text, imageUrl) }
        )
        recyclerView.adapter = adapter

        view.findViewById<View>(R.id.btnUserComment).setOnClickListener { showUserCommentDialog() }

        applyUserRoleAndStartListener(progressBar)

        builder.setView(view)
            .setTitle(getString(R.string.subtasks_dialog_title))
            .setPositiveButton(getString(R.string.close)) { dialog, _ -> dialog.dismiss() }

        return builder.create()
    }

    private fun applyUserRoleAndStartListener(progressBar: ProgressBar) {
        if (!isUser) adapter.setReadOnly(true)
        setupSubtasksListener(progressBar)
    }

    private fun setupSubtasksListener(progressBar: ProgressBar) {
        subtasksListener = db.collection("subtasks")
            .whereEqualTo("activityId", activityId)
            .addSnapshotListener { snapshot, error ->
                progressBar.visibility = View.GONE
                if (error != null) return@addSnapshotListener

                val subtaskList = snapshot?.map { doc ->
                    SubActivity(
                        id = doc.id,
                        title = doc.getString("description") ?: "",
                        isCompleted = doc.getBoolean("isCompleted") ?: false,
                        imageUrl = doc.getString("imageUrl"),
                        requireLocation = doc.getBoolean("requireLocation") ?: false,
                        groupId = doc.getString("groupId"),
                        groupOrder = (doc.getLong("groupOrder") ?: 0L).toInt(),
                        groupSize = (doc.getLong("groupSize") ?: 1L).toInt(),
                        caregiverComment = doc.getString("caregiverComment"),
                        caregiverCommentImageUrl = doc.getString("caregiverCommentImageUrl"),
                        userComment = doc.getString("userComment"),
                        userCommentImageUrl = doc.getString("userCommentImageUrl"),
                        startTime = doc.getTimestamp("startTime"),
                        endTime = doc.getTimestamp("endTime"),
                        completedLatitude = doc.getDouble("completedLatitude"),
                        completedLongitude = doc.getDouble("completedLongitude")
                    )
                } ?: emptyList()

                currentSubtasks = subtaskList.sortedBy { it.groupOrder }
                adapter.submitList(currentSubtasks)
                checkAndCompleteActivityIfNeeded()
            }
    }

    // NUOVA LOGICA: Gestisce il completamento della singola task e lo sblocco del gruppo successivo
    private fun handleSubtaskCompletion(subtask: SubActivity) {
        val now = Timestamp.now()
        val batch = db.batch()
        val subtaskRef = db.collection("subtasks").document(subtask.id)

        // 1. Aggiorna SOLO questa sotto-attività con il suo endTime reale
        batch.update(subtaskRef, "isCompleted", true)
        batch.update(subtaskRef, "endTime", now)

        // 2. Controlla se il gruppo di appartenenza è ora tutto completato
        val currentGroup = currentSubtasks.filter { it.groupId == subtask.groupId }
        val allOthersCompleted = currentGroup.filter { it.id != subtask.id }.all { it.isCompleted }

        if (allOthersCompleted) {
            // 3. Se il gruppo è finito, sblocca il gruppo con groupOrder successivo
            val nextOrder = (subtask.groupOrder ?: 0) + 1
            val nextGroup = currentSubtasks.filter { it.groupOrder == nextOrder }

            nextGroup.forEach { nextTask ->
                val nextRef = db.collection("subtasks").document(nextTask.id)
                batch.update(nextRef, "startTime", now)
            }
        }

        batch.commit().addOnSuccessListener {
            onSubtasksUpdated()
        }.addOnFailureListener {
            Toast.makeText(requireContext(), "Errore durante l'aggiornamento", Toast.LENGTH_SHORT).show()
        }
    }

    // --- Resto delle funzioni (Commenti, Notifiche, Location) rimaste invariate per brevità ---
    // (Mantieni le tue funzioni: showUserCommentDialog, saveUserComment, etc. qui sotto)

    private fun showUserCommentDialog() {
        pickedUri = null
        previewRef = null
        val v = layoutInflater.inflate(R.layout.dialog_user_subtask_comment, null)
        val sp = v.findViewById<Spinner>(R.id.spSubtasks)
        val et = v.findViewById<EditText>(R.id.etUserComment)
        val btnPick = v.findViewById<Button>(R.id.btnPickImage)
        val btnSend = v.findViewById<Button>(R.id.btnSend)
        val iv = v.findViewById<ImageView>(R.id.ivPreview)
        previewRef = iv
        iv.visibility = View.GONE

        val titles = currentSubtasks.map { it.title }
        sp.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, titles)
        btnPick.setOnClickListener { imagePicker.launch("image/*") }

        val dialog = AlertDialog.Builder(requireContext()).setTitle(getString(R.string.commenta)).setView(v).setNegativeButton(android.R.string.cancel, null).create()

        btnSend.setOnClickListener {
            val pos = sp.selectedItemPosition
            if (pos !in currentSubtasks.indices) return@setOnClickListener
            val st = currentSubtasks[pos]
            val comment = et.text?.toString()?.trim().orEmpty()
            if (comment.isEmpty()) return@setOnClickListener

            val uri = pickedUri
            if (uri == null) {
                saveUserComment(activityId, st.id, st.title, comment, null) { dialog.dismiss() }
            } else {
                val ref = storage.reference.child("comments_images/${UUID.randomUUID()}.jpg")
                ref.putFile(uri).continueWithTask { t -> ref.downloadUrl }.addOnSuccessListener { url ->
                    saveUserComment(activityId, st.id, st.title, comment, url.toString()) { dialog.dismiss() }
                }
            }
        }
        dialog.show()
    }

    private fun saveUserComment(activityId: String, subtaskId: String, subtaskTitle: String, comment: String, imageUrl: String?, onDone: () -> Unit) {
        val updates = if(isUser) hashMapOf("userComment" to comment) else hashMapOf("caregiverComment" to comment)
        if (imageUrl != null) updates[if(isUser) "userCommentImageUrl" else "caregiverCommentImageUrl"] = imageUrl

        db.collection("subtasks").document(subtaskId).update(updates as Map<String, Any>).addOnSuccessListener {
            if(isUser) addNotificationToCaregiver(activityId, subtaskTitle) else addNotificationToUser(activityId, subtaskTitle)
            onDone()
        }
    }

    private fun addNotificationToCaregiver(activityId: String, subtaskTitle: String) {
        db.collection("activities").document(activityId).get().addOnSuccessListener { doc ->
            val caregiverEmail = doc.getString("caregiverId") ?: return@addOnSuccessListener
            val notification = hashMapOf(
                "userId" to caregiverEmail, "subtasktitle" to subtaskTitle, "type" to "user_subtask_comment",
                "activityId" to activityId, "read" to false, "timestamp" to Timestamp.now()
            )
            db.collection("notifications").add(notification)
        }
    }

    private fun addNotificationToUser(activityId: String, subtaskTitle: String) {
        db.collection("activities").document(activityId).get().addOnSuccessListener { doc ->
            val userEmail = doc.getString("userId") ?: return@addOnSuccessListener
            val notification = hashMapOf(
                "userId" to userEmail, "subtasktitle" to subtaskTitle, "type" to "caregiver_subtask_comment",
                "activityId" to activityId, "read" to false, "timestamp" to Timestamp.now()
            )
            db.collection("notifications").add(notification)
        }
    }

    private fun requestLocationPermissions() {
        locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    private fun checkAndCompleteActivityIfNeeded() {
        val allGroupsCompleted = currentSubtasks.all { it.isCompleted }
        if (allGroupsCompleted && currentSubtasks.isNotEmpty()) {
            db.collection("activities").document(activityId).get().addOnSuccessListener { doc ->
                if (!(doc.getBoolean("isCompleted") ?: false)) {
                    val updates = hashMapOf<String, Any>(
                        "isCompleted" to true,
                        "endTime" to Timestamp.now()
                    )
                    db.collection("activities").document(activityId).update(updates).addOnSuccessListener {
                        incrementUserActivityCount()
                        doc.getString("caregiverId")?.let { sendNotification(it, doc.getString("title") ?: "") }
                        onSubtasksUpdated()
                    }
                }
            }
        }
    }

    private fun incrementUserActivityCount() {
        val email = auth.currentUser?.email ?: return
        db.collection("users").whereEqualTo("email", email).get().addOnSuccessListener {
            it.firstOrNull()?.reference?.update("completedActivities", FieldValue.increment(1))
        }
    }

    private fun showReadCommentDialog(comment: String?, imageUrl: String?) {
        val v = layoutInflater.inflate(R.layout.dialog_view_comment, null)
        v.findViewById<TextView>(R.id.tvDialogTitle).text = if (isUser) getString(R.string.caregiver_comment_title) else getString(R.string.user_comment_title)
        v.findViewById<TextView>(R.id.tvDialogComment).text = comment ?: getString(R.string.no_comment_available)
        val btn = v.findViewById<Button>(R.id.btnOpenImage)
        if (!imageUrl.isNullOrBlank()) {
            btn.visibility = View.VISIBLE
            btn.setOnClickListener { startActivity(Intent(requireContext(), FullscreenImageActivity::class.java).putExtra("imageUrl", imageUrl)) }
        } else btn.visibility = View.GONE
        AlertDialog.Builder(requireContext()).setView(v).setPositiveButton(android.R.string.ok, null).show()
    }

    private fun sendNotification(caregiverId: String, activityTitle: String) {
        val notification = hashMapOf(
            "type" to "activity_completed", "userId" to caregiverId, "activityId" to activityId,
            "activityTitle" to activityTitle, "read" to false, "timestamp" to Timestamp.now()
        )
        db.collection("notifications").add(notification)
    }

    override fun onDismiss(dialog: DialogInterface) { super.onDismiss(dialog); cleanupListeners() }
    override fun onDestroy() { super.onDestroy(); cleanupListeners() }
    private fun cleanupListeners() { subtasksListener?.remove(); subtasksListener = null }
}