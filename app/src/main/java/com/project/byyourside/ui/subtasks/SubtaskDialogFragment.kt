package com.project.byyourside.ui.subtasks

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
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

    // stato per il dialog "Commenta"
    private var pickedUri: Uri? = null
    private var previewRef: ImageView? = null

    private val imagePicker = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        pickedUri = uri
        uri?.let { previewRef?.apply { setImageURI(it); visibility = View.VISIBLE } }
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineLocationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseLocationGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        if (!fineLocationGranted && !coarseLocationGranted) {
            AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.location_permission_required_title))
                .setMessage(getString(R.string.location_permission_required_message))
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }

    private val locationConfirmLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onSubtasksUpdated()
        } else {
            adapter.notifyDataSetChanged()
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val builder = AlertDialog.Builder(requireContext())
        val inflater = requireActivity().layoutInflater
        val view = inflater.inflate(R.layout.fragment_dialog_subtasks, null)

        val progressBar = view.findViewById<ProgressBar>(R.id.progressBar)
        progressBar.visibility = View.VISIBLE

        val recyclerView = view.findViewById<RecyclerView>(R.id.subtaskRecyclerView)
        recyclerView.layoutManager = LinearLayoutManager(requireContext())

        adapter = SubtaskAdapter(
            requireContext(),
            onSubtaskStatusChanged = { onSubtasksUpdated() },
            requestLocationPermission = { requestLocationPermissions() },
            locationConfirmLauncher = locationConfirmLauncher,
            isUser = isUser,
            onCommentClick = { text, imageUrl ->
                showReadCommentDialog(text, imageUrl)
            }
        )
        recyclerView.adapter = adapter
        recyclerView.itemAnimator = null

        // Bottone "Commenta" nel footer del dialog (vale sia per user che per caregiver)
        view.findViewById<View>(R.id.btnUserComment).setOnClickListener {
            showUserCommentDialog()
        }

        // PRIMA carico il ruolo dell'utente e imposto readOnly, POI ascolto le sottotask
        applyUserRoleAndStartListener(progressBar)

        builder.setView(view)
            .setTitle(getString(R.string.subtasks_dialog_title))
            .setPositiveButton(getString(R.string.close)) { dialog, _ ->
                dialog.dismiss()
            }

        return builder.create()
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        cleanupListeners()
    }

    override fun onDestroy() {
        super.onDestroy()
        cleanupListeners()
    }

    private fun cleanupListeners() {
        subtasksListener?.remove()
        subtasksListener = null
    }

    private fun applyUserRoleAndStartListener(progressBar: ProgressBar) {
        if (!isUser)
            adapter.setReadOnly(true)
        setupSubtasksListener(progressBar)
    }


    private fun setupSubtasksListener(progressBar: ProgressBar) {
        subtasksListener = db.collection("subtasks")
            .whereEqualTo("activityId", activityId)
            .addSnapshotListener { snapshot, error ->
                progressBar.visibility = View.GONE

                if (error != null) {
                    Log.e("SubtaskDialog", "Errore nel caricamento sottotask", error)
                    Toast.makeText(requireContext(), getString(R.string.err_load_subtasks), Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }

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
                        activityIdRef = doc.getString("activityId")
                    )
                } ?: emptyList()

                val sortedSubtasks = subtaskList.sortedWith(
                    compareBy({ it.groupOrder ?: 0 }, { it.groupId ?: "" })
                )

                currentSubtasks = sortedSubtasks
                adapter.submitList(sortedSubtasks)

                checkAndCompleteActivityIfNeeded()
            }
    }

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
        sp.adapter =
            ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, titles)

        btnPick.setOnClickListener { imagePicker.launch("image/*") }

        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.commenta))
            .setView(v)
            .setNegativeButton(android.R.string.cancel, null)
            .create()

        btnSend.setOnClickListener {
            val pos = sp.selectedItemPosition
            if (pos !in currentSubtasks.indices) {
                Toast.makeText(requireContext(), getString(R.string.err_select_subtask), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val subtask = currentSubtasks[pos]
            val subtaskId = subtask.id
            val subtaskTitle = subtask.title
            val comment = et.text?.toString()?.trim().orEmpty()
            if (comment.isEmpty()) {
                Toast.makeText(requireContext(), getString(R.string.err_write_comment), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val uri = pickedUri
            if (uri == null) {
                saveUserComment(activityId, subtaskId, subtaskTitle, comment, null) { dialog.dismiss() }
            } else {
                val ref = storage.reference.child("comments_images/${UUID.randomUUID()}.jpg")
                ref.putFile(uri)
                    .continueWithTask { t ->
                        if (!t.isSuccessful) throw t.exception ?: Exception("Upload fallito")
                        ref.downloadUrl
                    }
                    .addOnSuccessListener { url ->
                        saveUserComment(
                            activityId,
                            subtaskId,
                            subtaskTitle,
                            comment,
                            url.toString()
                        ) { dialog.dismiss() }
                    }
                    .addOnFailureListener {
                        Toast.makeText(requireContext(), getString(R.string.err_upload_comment_image), Toast.LENGTH_SHORT).show()
                    }
            }
        }

        dialog.show()
    }

    private fun saveUserComment(
        activityId: String,
        subtaskId: String,
        subtaskTitle: String,
        comment: String,
        imageUrl: String?,
        onDone: () -> Unit
    ) {
        var updates: HashMap<String, Any>
        if(isUser) {
            updates = hashMapOf(
                "userComment" to comment,
            )
            if (imageUrl != null) updates["userCommentImageUrl"] = imageUrl
        }
        else{
            updates = hashMapOf(
                "caregiverComment" to comment,
            )
            if (imageUrl != null) updates["caregiverCommentImageUrl"] = imageUrl
        }

        db.collection("subtasks").document(subtaskId)
            .update(updates)
            .addOnSuccessListener {
                if(isUser)
                    addNotificationToCaregiver(activityId, subtaskTitle)
                else
                    addNotificationToUser(activityId, subtaskTitle)
                Toast.makeText(requireContext(), getString(R.string.comment_sent), Toast.LENGTH_SHORT).show()
                onDone()
            }
            .addOnFailureListener {
                Toast.makeText(requireContext(), getString(R.string.err_save_comment), Toast.LENGTH_SHORT).show()            }
    }

    private fun addNotificationToCaregiver(activityId: String, subtaskTitle: String) {
        Log.e("Notifications", "INIZIO INVIO NOTIFICHE")
        db.collection("activities").document(activityId).get()
            .addOnSuccessListener { doc ->
                val caregiverEmail = doc.getString("caregiverId")
                val sharedPreferences = requireContext().getSharedPreferences("UserProgress", Context.MODE_PRIVATE)
                val completeName = sharedPreferences.getString("completeName", "Utente") ?: "Utente"
                if (caregiverEmail.isNullOrBlank()) {
                    Log.e("Notifications", "CaregiverId mancante per activity $activityId")
                    return@addOnSuccessListener
                }

                val notification = hashMapOf(
                    "userId" to caregiverEmail,
                    "subtasktitle" to subtaskTitle,
                    "utente" to completeName,
                    "type" to "user_subtask_comment",
                    "activityId" to activityId,
                    "read" to false,
                    "timestamp" to Timestamp.now()
                )

                db.collection("notifications")
                    .add(notification)
                    .addOnSuccessListener {
                        Log.d("Notifications", "Notifica (user->caregiver) creata")
                    }
                    .addOnFailureListener { e ->
                        Log.e("Notifications", "Errore creazione notifica: ${e.message}")
                    }
            }
            .addOnFailureListener { e ->
                Log.e("Notifications", "Errore lettura activity: ${e.message}")
            }
    }
    private fun addNotificationToUser(activityId: String, subtaskTitle: String) {
        Log.e("Notifications", "INIZIO INVIO NOTIFICHE")
        db.collection("activities").document(activityId).get()
            .addOnSuccessListener { doc ->
                val userEmail = doc.getString("userId")
                val sharedPreferences = requireContext().getSharedPreferences("UserProgress", Context.MODE_PRIVATE)
                val completeName = sharedPreferences.getString("completeName", "Utente") ?: "Utente"
                if (userEmail.isNullOrBlank()) {
                    Log.e("Notifications", "UserId mancante per activity $activityId")
                    return@addOnSuccessListener
                }

                val notification = hashMapOf(
                    "userId" to userEmail,
                    "subtasktitle" to subtaskTitle,
                    "utente" to completeName,
                    "type" to "caregiver_subtask_comment",
                    "activityId" to activityId,
                    "read" to false,
                    "timestamp" to Timestamp.now()
                )

                db.collection("notifications")
                    .add(notification)
                    .addOnSuccessListener {
                        Log.d("Notifications", "Notifica (caregiver->user) creata")
                    }
                    .addOnFailureListener { e ->
                        Log.e("Notifications", "Errore creazione notifica: ${e.message}")
                    }
            }
            .addOnFailureListener { e ->
                Log.e("Notifications", "Errore lettura activity: ${e.message}")
            }
    }

    private fun requestLocationPermissions() {
        val ctx = context ?: return
        when {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED -> Unit

            ContextCompat.checkSelfPermission(
                ctx,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED -> Unit

            shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) -> {
                AlertDialog.Builder(requireContext())
                    .setTitle(getString(R.string.location_permission_dialog_title))
                    .setMessage(getString(R.string.location_permission_dialog_message))
                    .setPositiveButton(getString(R.string.location_permission_allow)) { _, _ ->
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                    .setNegativeButton("Annulla", null)
                    .show()
            }

            else -> {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }
    }

    private fun checkAndCompleteActivityIfNeeded() {
        val groups = currentSubtasks.groupBy { it.groupId ?: "" }
        val completedGroups = groups.filterValues { group ->
            group.all { it.isCompleted }
        }
        val allGroupsCompleted = completedGroups.size == groups.size

        if (allGroupsCompleted && currentSubtasks.isNotEmpty()) {
            db.collection("activities").document(activityId)
                .get()
                .addOnSuccessListener { doc ->
                    val isAlreadyCompleted = doc.getBoolean("isCompleted") ?: false
                    val caregiverId = doc.getString("caregiverId")
                    val activityTitle = doc.getString("title") ?: "Attività"
                    if (!isAlreadyCompleted) {
                        val updates = hashMapOf<String, Any>(
                            "isCompleted" to true,
                            "endTime" to Timestamp.now()
                        )

                        db.collection("activities").document(activityId)
                            .update(updates)
                            .addOnSuccessListener {
                                incrementUserActivityCount()
                                if (caregiverId != null) {
                                    sendNotification(caregiverId, activityTitle)
                                }
                                if (isAdded) {
                                    Toast.makeText(
                                        requireContext(),
                                        getString(R.string.activity_completed_message),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onSubtasksUpdated()
                                }
                            }
                            .addOnFailureListener {
                                Log.e("SubtaskDialog", "Errore completamento attività", it)
                            }
                    }
                }
                .addOnFailureListener {
                    Log.e("SubtaskDialog", "Errore nel completare l'attività", it)
                }
        }
    }

    private fun incrementUserActivityCount() {
        val currentUserEmail = auth.currentUser?.email ?: return

        db.collection("users")
            .whereEqualTo("email", currentUserEmail)
            .limit(1)
            .get()
            .addOnSuccessListener { documents ->
                val userDoc = documents.firstOrNull()
                userDoc?.reference?.update("completedActivities", FieldValue.increment(1))
                    ?.addOnSuccessListener {
                        Log.d("Gamification", "Contatore attività incrementato")
                    }?.addOnFailureListener { e ->
                        Log.e("Gamification", "Errore incremento contatore", e)
                    }
            }
    }

    private fun showReadCommentDialog(
        comment: String?,
        imageUrl: String?
    ) {
        val ctx = requireContext()
        val v = layoutInflater.inflate(R.layout.dialog_view_comment, null)

        val tvTitle = v.findViewById<TextView>(R.id.tvDialogTitle)
        val tvComment = v.findViewById<TextView>(R.id.tvDialogComment)
        val btnOpenImage = v.findViewById<Button>(R.id.btnOpenImage)

        val titleText = if (isUser)
            getString(R.string.caregiver_comment_title)
        else
            getString(R.string.user_comment_title)
        tvTitle.text = titleText

        tvComment.text = if (!comment.isNullOrBlank())
            comment
        else
            ctx.getString(R.string.no_comment_available)

        if (!imageUrl.isNullOrBlank()) {
            btnOpenImage.visibility = View.VISIBLE
            btnOpenImage.setOnClickListener {
                val i = Intent(ctx, FullscreenImageActivity::class.java)
                i.putExtra("imageUrl", imageUrl)
                startActivity(i)
            }
        } else {
            btnOpenImage.visibility = View.GONE
        }

        AlertDialog.Builder(ctx)
            .setView(v)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun sendNotification(caregiverId: String, activityTitle: String) {

        val sharedPreferences = requireContext().getSharedPreferences("UserProgress", Context.MODE_PRIVATE)
        val userName = sharedPreferences.getString("completeName", "L'utente") ?: "L'utente"

        val notification = hashMapOf(
            "type" to "activity_completed",
            "userId" to caregiverId,
            "activityId" to activityId,
            "activityTitle" to activityTitle,
            "utente" to userName,
            "read" to false,
            "timestamp" to Timestamp.now()
        )

        db.collection("notifications")
            .add(notification)
            .addOnSuccessListener {
                Log.d("Notifications", "Notifica completamento attività inviata al caregiver")
            }
            .addOnFailureListener { e ->
                Log.e("Notifications", "Errore invio notifica completamento: ${e.message}")
            }
    }
}