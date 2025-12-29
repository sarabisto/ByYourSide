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

/**
 * DialogFragment che mostra e gestisce le sotto-attività associate a una specifica attività.
 *
 * Funzionalità principali:
 * - ascolto realtime delle sotto-attività su Firestore (collection `subtasks`)
 * - visualizzazione lista con [SubtaskAdapter]
 * - completamento sotto-attività e gestione sblocco dei gruppi successivi (gruppi/parallelo)
 * - aggiunta commenti (utente o caregiver) con eventuale immagine (Firebase Storage)
 * - gestione della richiesta permessi e conferma posizione per sotto-attività che richiedono location
 * - completamento automatico dell’attività principale quando tutte le sotto-attività risultano completate
 * - incremento contatore attività completate dell’utente e invio notifica al caregiver
 *
 * @property activityId id dell’attività principale a cui appartengono le sotto-attività
 * @property isUser true se l’utente loggato è un utente (esecutore), false se è caregiver
 * @property onSubtasksUpdated callback invocata dopo aggiornamenti importanti (es. completamento o commenti)
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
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

    /**
     * Launcher per selezionare un’immagine dalla galleria.
     * Aggiorna [pickedUri] e la preview nell’UI del dialog commento.
     */
    private val imagePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        pickedUri = uri
        // Preview immediata dell’immagine selezionata: non salva nulla finché non si preme "Invia"
        uri?.let { previewRef?.apply { setImageURI(it); visibility = View.VISIBLE } }
    }

    /**
     * Launcher per richiedere i permessi di localizzazione (fine/coarse).
     * In caso di rifiuto di entrambi, mostra un alert.
     */
    private val locationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        val fine = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarse = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        // Se entrambi negati, informiamo l’utente: senza permessi non può completare le task che richiedono posizione
        if (!fine && !coarse) {
            AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.location_permission_required_title))
                .setMessage(getString(R.string.location_permission_required_message))
                .setPositiveButton(android.R.string.ok, null).show()
        }
    }

    /**
     * Launcher per la schermata di conferma posizione (StartActivityForResult).
     * Quando la conferma va a buon fine, invoca [onSubtasksUpdated].
     */
    private val locationConfirmLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onSubtasksUpdated()
        }
    }

    /**
     * Crea e restituisce il dialog che contiene la lista delle sotto-attività.
     *
     * Inizializza:
     * - RecyclerView e adapter
     * - pulsante per commento utente
     * - listener Firestore realtime per aggiornare la lista
     */
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val builder = AlertDialog.Builder(requireContext())
        val view = requireActivity().layoutInflater.inflate(R.layout.fragment_dialog_subtasks, null)

        val progressBar = view.findViewById<ProgressBar>(R.id.progressBar)
        val recyclerView = view.findViewById<RecyclerView>(R.id.subtaskRecyclerView)
        recyclerView.layoutManager = LinearLayoutManager(requireContext())

        adapter = SubtaskAdapter(
            requireContext(),
            // Callback chiamata quando l’utente marca una sotto-attività come completata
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

    /**
     * Applica le impostazioni legate al ruolo e avvia il listener realtime.
     * Se l’utente non è user (quindi caregiver), la lista viene resa in sola lettura.
     *
     * @param progressBar progress mostrato durante il caricamento iniziale
     */
    private fun applyUserRoleAndStartListener(progressBar: ProgressBar) {
        if (!isUser) adapter.setReadOnly(true)
        setupSubtasksListener(progressBar)
    }

    /**
     * Imposta il listener realtime sulle sotto-attività relative a [activityId].
     * Mappa i documenti Firestore su [SubActivity], ordina la lista e aggiorna l’adapter.
     * Alla fine, verifica se l’attività principale può essere marcata come completata.
     *
     * @param progressBar progress mostrato durante il caricamento
     */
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

    /**
     * Gestisce il completamento di una singola sotto-attività e l’eventuale sblocco del gruppo successivo.
     *
     * Logica:
     * 1) marca la sotto-attività come completata e imposta il suo `endTime`
     * 2) verifica se tutte le altre sotto-attività del gruppo corrente sono completate
     * 3) se il gruppo è completato, imposta `startTime` per le sotto-attività del gruppo successivo (groupOrder + 1)
     *
     * @param subtask sotto-attività appena completata
     */
    private fun handleSubtaskCompletion(subtask: SubActivity) {
        val now = Timestamp.now()
        val batch = db.batch()
        val subtaskRef = db.collection("subtasks").document(subtask.id)

        // 1. Aggiorna solo questa sotto-attività con il suo endTime reale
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

    /**
     * Mostra il dialog per inserire un commento su una sotto-attività, con scelta della sotto-attività via Spinner.
     *
     * Se viene selezionata un’immagine:
     * - carica su Firebase Storage
     * - salva l’URL nel documento della sotto-attività
     *
     * Salva commento in campi diversi a seconda del ruolo:
     * - user: `userComment`, `userCommentImageUrl`
     * - caregiver: `caregiverComment`, `caregiverCommentImageUrl`
     */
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
                // Nessuna immagine: salvo solo testo
                saveUserComment(activityId, st.id, st.title, comment, null) { dialog.dismiss() }
            } else {
                // Con immagine: upload su Storage e salvo l’URL su Firestore
                val ref = storage.reference.child("comments_images/${UUID.randomUUID()}.jpg")
                ref.putFile(uri).continueWithTask { t -> ref.downloadUrl }.addOnSuccessListener { url ->
                    saveUserComment(activityId, st.id, st.title, comment, url.toString()) { dialog.dismiss() }
                }
            }
        }
        dialog.show()
    }

    /**
     * Salva il commento sul documento Firestore della sotto-attività e invia la notifica al destinatario.
     *
     * @param activityId id dell’attività principale
     * @param subtaskId id della sotto-attività commentata
     * @param subtaskTitle titolo della sotto-attività (usato per la notifica)
     * @param comment testo del commento
     * @param imageUrl url dell’immagine (opzionale) associata al commento
     * @param onDone callback invocata a fine operazione
     */
    private fun saveUserComment(activityId: String, subtaskId: String, subtaskTitle: String, comment: String, imageUrl: String?, onDone: () -> Unit) {
        val updates = if(isUser) hashMapOf("userComment" to comment) else hashMapOf("caregiverComment" to comment)
        if (imageUrl != null) updates[if(isUser) "userCommentImageUrl" else "caregiverCommentImageUrl"] = imageUrl

        db.collection("subtasks").document(subtaskId).update(updates as Map<String, Any>).addOnSuccessListener {
            if(isUser) addNotificationToCaregiver(activityId, subtaskTitle) else addNotificationToUser(activityId, subtaskTitle)
            onDone()
        }
    }

    /**
     * Crea una notifica destinata al caregiver quando l’utente inserisce un commento su una sotto-attività.
     *
     * Recupera il caregiver tramite documento `activities/{activityId}` (campo `caregiverId`)
     * e salva un documento in `notifications`.
     *
     * @param activityId id dell’attività
     * @param subtaskTitle titolo della sotto-attività commentata
     */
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

    /**
     * Crea una notifica destinata all’utente quando il caregiver inserisce un commento su una sotto-attività.
     *
     * Recupera l’utente tramite documento `activities/{activityId}` (campo `userId`)
     * e salva un documento in `notifications`.
     *
     * @param activityId id dell’attività
     * @param subtaskTitle titolo della sotto-attività commentata
     */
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

    /**
     * Richiede i permessi di localizzazione necessari per le sotto-attività che prevedono conferma posizione.
     */
    private fun requestLocationPermissions() {
        locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    /**
     * Verifica se tutte le sotto-attività risultano completate e, se lo sono,
     * marca l’attività principale come completata impostando `isCompleted` ed `endTime`.
     *
     * Inoltre:
     * - incrementa il contatore `completedActivities` dell’utente
     * - invia una notifica al caregiver
     * - invoca [onSubtasksUpdated]
     */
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

    /**
     * Incrementa su Firestore il contatore delle attività completate dall’utente loggato
     * (`users.completedActivities`), usando [FieldValue.increment].
     */
    private fun incrementUserActivityCount() {
        val email = auth.currentUser?.email ?: return
        db.collection("users").whereEqualTo("email", email).get().addOnSuccessListener {
            it.firstOrNull()?.reference?.update("completedActivities", FieldValue.increment(1))
        }
    }

    /**
     * Mostra un dialog in sola lettura con il commento associato a una sotto-attività.
     * Se presente anche un’immagine, permette di aprirla in [FullscreenImageActivity].
     *
     * @param comment testo del commento (opzionale)
     * @param imageUrl url dell’immagine associata (opzionale)
     */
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

    /**
     * Crea una notifica generica quando l’attività viene completata,
     * salvandola nella collection `notifications`.
     *
     * @param caregiverId destinatario della notifica (email caregiver)
     * @param activityTitle titolo dell’attività completata
     */
    private fun sendNotification(caregiverId: String, activityTitle: String) {
        val notification = hashMapOf(
            "type" to "activity_completed", "userId" to caregiverId, "activityId" to activityId,
            "activityTitle" to activityTitle, "read" to false, "timestamp" to Timestamp.now()
        )
        db.collection("notifications").add(notification)
    }

    /** Rimuove i listener quando il dialog viene chiuso. */
    override fun onDismiss(dialog: DialogInterface) { super.onDismiss(dialog); cleanupListeners() }

    /** Rimuove i listener quando il fragment viene distrutto. */
    override fun onDestroy() { super.onDestroy(); cleanupListeners() }

    /**
     * Rimuove il listener realtime alle sotto-attività se presente,
     * prevenendo leak e aggiornamenti dopo la chiusura del dialog.
     */
    private fun cleanupListeners() { subtasksListener?.remove(); subtasksListener = null }
}