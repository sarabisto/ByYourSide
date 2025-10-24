package com.project.byyourside

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.DialogInterface
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.storage.FirebaseStorage
import java.util.UUID
import androidx.core.content.edit

class SubtaskDialogFragment(
    private val activityId: String,
    private val onSubtasksUpdated: () -> Unit
) : DialogFragment() {

    private val db by lazy { FirebaseFirestore.getInstance() }
    private val storage by lazy { FirebaseStorage.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }

    private var subtasksListener: ListenerRegistration? = null
    private var activityListener: ListenerRegistration? = null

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
                .setTitle("Permesso richiesto")
                .setMessage("Il permesso di localizzazione è necessario per completare questa sottoattività.")
                .setPositiveButton("OK", null)
                .show()
        }
    }

    private val locationConfirmLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            // Lo SnapshotListener si aggiornerà automaticamente
            onSubtasksUpdated()
            checkAndCompleteActivityIfNeeded()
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

        // CORREZIONE: Rimossa la lambda con parametri non necessari
        adapter = SubtaskAdapter(
            requireContext(),
            onSubtaskStatusChanged = {
                // Questo viene chiamato quando lo stato di un subtask cambia
                onSubtasksUpdated()
                checkAndCompleteActivityIfNeeded()
            },
            requestLocationPermission = { requestLocationPermissions() },
            locationConfirmLauncher = locationConfirmLauncher
        )
        recyclerView.adapter = adapter
        recyclerView.itemAnimator = null

        // Bottone "Commenta" nel footer del dialog
        view.findViewById<View>(R.id.btnUserComment).setOnClickListener {
            showUserCommentDialog()
        }

        // Carica sottotask con listener in tempo reale
        setupSubtasksListener(progressBar)

        builder.setView(view)
            .setTitle("Sotto-attività")
            .setPositiveButton("Chiudi") { dialog, _ ->
                dialog.dismiss()
            }

        return builder.create()
    }

    // CORREZIONE: Usa onDismiss() invece di setOnDismissListener()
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
        activityListener?.remove()
        subtasksListener = null
        activityListener = null
    }

    private fun setupSubtasksListener(progressBar: ProgressBar) {
        subtasksListener = db.collection("subtasks")
            .whereEqualTo("activityId", activityId)
            .addSnapshotListener { snapshot, error ->
                progressBar.visibility = View.GONE

                if (error != null) {
                    Log.e("SubtaskDialog", "Errore nel caricamento sottotask", error)
                    Toast.makeText(requireContext(), "Errore nel caricamento", Toast.LENGTH_SHORT).show()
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
                        activityIdRef = doc.getString("activityId")
                    )
                } ?: emptyList()

                val sortedSubtasks = subtaskList.sortedWith(
                    compareBy({ it.groupOrder ?: 0 }, { it.groupId ?: "" })
                )

                currentSubtasks = sortedSubtasks
                adapter.submitList(sortedSubtasks)

                // Controlla completamento attività
                checkAndCompleteActivityIfNeeded()
            }
    }

    // CORREZIONE: Metodo per aggiornare lo stato del subtask (se necessario nell'adapter)
    private fun updateSubtaskStatus(subtaskId: String, isCompleted: Boolean) {
        db.collection("subtasks").document(subtaskId)
            .update("isCompleted", isCompleted)
            .addOnSuccessListener {
                // Lo SnapshotListener si aggiornerà automaticamente
                onSubtasksUpdated()
            }
            .addOnFailureListener {
                Toast.makeText(requireContext(), "Errore nell'aggiornamento", Toast.LENGTH_SHORT).show()
                // Forza il refresh per ripristinare lo stato precedente
                loadSubtasks()
            }
    }

    private fun loadSubtasks() {
        // Metodo di fallback per forzare il refresh
        db.collection("subtasks")
            .whereEqualTo("activityId", activityId)
            .get()
            .addOnSuccessListener { result ->
                val subtaskList = result.map { doc ->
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
                        activityIdRef = doc.getString("activityId")
                    )
                }

                val sortedSubtasks = subtaskList.sortedWith(
                    compareBy({ it.groupOrder ?: 0 }, { it.groupId ?: "" })
                )

                currentSubtasks = sortedSubtasks
                adapter.submitList(sortedSubtasks)
            }
    }

    // -------------------- Dialog "Commenta" UTENTE (stesso stile del dialog) --------------------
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

        // Popola lo spinner con i titoli delle sotto-attività correnti
        val titles = currentSubtasks.map { it.title }
        sp.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, titles)

        btnPick.setOnClickListener { imagePicker.launch("image/*") }

        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.commenta))
            .setView(v)
            .setNegativeButton(android.R.string.cancel, null)
            .create()

        btnSend.setOnClickListener {
            val pos = sp.selectedItemPosition
            if (pos !in currentSubtasks.indices) {
                Toast.makeText(requireContext(), "Seleziona una sotto-attività.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val subtask = currentSubtasks[pos]
            val subtaskId = subtask.id
            val subtaskTitle = subtask.title
            val comment = et.text?.toString()?.trim().orEmpty()
            if (comment.isEmpty()) {
                Toast.makeText(requireContext(), "Scrivi un commento.", Toast.LENGTH_SHORT).show()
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
                        saveUserComment(activityId, subtaskId, subtaskTitle, comment, url.toString()) { dialog.dismiss() }
                    }
                    .addOnFailureListener {
                        Toast.makeText(requireContext(), "Upload immagine fallito.", Toast.LENGTH_SHORT).show()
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
        val updates = hashMapOf<String, Any>(
            "userComment" to comment,
            "userCommentBy" to (auth.currentUser?.email ?: ""),
            "userCommentAt" to System.currentTimeMillis()
        )
        if (imageUrl != null) updates["userCommentImageUrl"] = imageUrl

        db.collection("subtasks").document(subtaskId)
            .update(updates)
            .addOnSuccessListener {
                addNotificationToCaregiver(activityId, subtaskTitle)
                Toast.makeText(requireContext(), "Commento inviato", Toast.LENGTH_SHORT).show()
                onDone()
            }
            .addOnFailureListener {
                Toast.makeText(requireContext(), "Errore salvataggio", Toast.LENGTH_SHORT).show()
            }
    }
    // --------------------------------------------------------------------------------------------

    private fun addNotificationToCaregiver(activityId: String, subtaskTitle: String) {
        Log.e("Notifications", "INIZIO INVIO NOTIFICHE")
        db.collection("activities").document(activityId).get()
            .addOnSuccessListener { doc ->
                val caregiverEmail = doc.getString("caregiverId")
                val userEmail = auth.currentUser?.email ?: ""

                if (caregiverEmail.isNullOrBlank()) {
                    Log.e("Notifications", "CaregiverId mancante per activity $activityId")
                    return@addOnSuccessListener
                }

                val notification = hashMapOf(
                    "userId" to caregiverEmail,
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

    private fun requestLocationPermissions() {
        when {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED -> Unit

            shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) -> {
                AlertDialog.Builder(requireContext())
                    .setTitle("Permesso di localizzazione")
                    .setMessage("Questa sottoattività richiede la tua posizione per essere completata.")
                    .setPositiveButton("Concedi") { _, _ ->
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
                .update("isCompleted", true)
                .addOnSuccessListener {
                    val sp = requireContext()
                        .getSharedPreferences("UserProgress", android.content.Context.MODE_PRIVATE)
                    val completed = sp.getInt("completedActivities", 0)
                    sp.edit { putInt("completedActivities", completed + 1) }

                    // Notifica il parent
                    onSubtasksUpdated()

                    Toast.makeText(requireContext(), "Attività completata!", Toast.LENGTH_SHORT).show()
                }
                .addOnFailureListener {
                    Log.e("SubtaskDialog", "Errore nel completare l'attività", it)
                }
        }
    }
}