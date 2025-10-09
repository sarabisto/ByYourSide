package com.project.byyourside

import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.util.*
import android.app.AlertDialog
import android.text.Editable
import android.text.TextWatcher

class AddActivity : AppCompatActivity() {

    private lateinit var editTitle: EditText
    private lateinit var editDescription: EditText
    private lateinit var subtaskContainer: LinearLayout
    private lateinit var buttonPickImage: Button
    private lateinit var imagePreview: ImageView
    private lateinit var buttonSaveActivity: Button
    private lateinit var buttonAddSubtask: ImageButton
    private lateinit var autoCompleteUser: AutoCompleteTextView
    private lateinit var buttonSelectDate: Button
    private lateinit var textSelectedDate: TextView
    private var selectedDate: String? = null

    private var selectedImageUri: Uri? = null
    private var selectedUserId: String? = null
    private var isSaving = false
    private val subtaskImageData = mutableMapOf<Int, Pair<Uri?, ImageButton>>()
    private var currentImageRequestIndex: Int = -1
    private val usersList = mutableListOf<Pair<String, String>>()

    private val subtaskRequireLocation = mutableMapOf<Int, Boolean>()

    private val imagePickerLauncher = registerForActivityResult(ActivityResultContracts.GetContent()){
        uri -> if(uri != null){
            selectedImageUri = uri
            imagePreview.setImageURI(selectedImageUri)
        }
    }

    private val subtaskImagePickerLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && currentImageRequestIndex >= 0) {
            val existing = subtaskImageData[currentImageRequestIndex]
            if (existing != null) {
                subtaskImageData[currentImageRequestIndex] = Pair(uri, existing.second)

                // cambia il colore del bottone in verde
                existing.second.setColorFilter(ContextCompat.getColor(this, R.color.green))
            }

            Toast.makeText(this, "Immagine selezionata per sotto-attività ${currentImageRequestIndex + 1}", Toast.LENGTH_SHORT).show()
        }
    }

    private val db = FirebaseFirestore.getInstance()
    private val storage = FirebaseStorage.getInstance()
    private val currentUser = FirebaseAuth.getInstance().currentUser

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_activity)
        //inizializza le view
        initViews()
        //carica lista utenti associati
        loadAssiciatedUsers()
        //setup listeners
        setupListeners()
        //aggiunge 3 campi sottotask
        repeat(3) { addSubtaskField() }

    }

    private fun initViews() {
        editTitle = findViewById(R.id.Title)
        editDescription = findViewById(R.id.Description)
        subtaskContainer = findViewById(R.id.subtaskContainer)
        buttonPickImage = findViewById(R.id.buttonPickImage)
        imagePreview = findViewById(R.id.imagePreview)
        buttonSaveActivity = findViewById(R.id.buttonSaveActivity)
        buttonAddSubtask = findViewById(R.id.buttonAddSubtask)
        autoCompleteUser = findViewById(R.id.autoCompleteUser)
        buttonSelectDate = findViewById(R.id.buttonSelectDate)
        textSelectedDate = findViewById(R.id.textSelectedDate)
    }

    private fun loadAssiciatedUsers() {
        currentUser?.email?.let { caregiverId ->
            db.collection("relazioni")
                .whereEqualTo("caregiverId", caregiverId)
                .get()
                .addOnSuccessListener { documents ->
                    val userIds = documents.map { it.getString("userId") ?: "" }

                    if (userIds.isNotEmpty()) {
                        db.collection("users")
                            .whereIn("email", userIds)
                            .get()
                            .addOnSuccessListener { userDocs ->
                                usersList.clear()
                                userDocs.forEach { doc ->
                                    val name = doc.getString("name") ?: ""
                                    val surname = doc.getString("surname") ?: ""
                                    usersList.add(Pair(doc.getString("email") ?: "", "$name $surname"))
                                }

                                setupUserDropdown()
                            }
                    }
                    else{
                        Toast.makeText(this, "Nessun utente associato trovato", Toast.LENGTH_SHORT).show()
                    }
                }
        }
    }

    private fun setupUserDropdown() {
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_dropdown_item_1line,
            usersList.map { it.second }
        )

        autoCompleteUser.setAdapter(adapter)
        autoCompleteUser.setOnItemClickListener { _, _, position, _ ->
            selectedUserId = usersList[position].first
            checkSaveButtonState()
        }
    }

    private fun setupListeners(){
        buttonSaveActivity.isEnabled = false
        buttonSaveActivity.alpha = 0.5f

        buttonAddSubtask.setOnClickListener {
            addSubtaskField()
        }

        buttonPickImage.setOnClickListener {
            pickImageFromGallery()
        }

        buttonSaveActivity.setOnClickListener {
            if (isSaving) return@setOnClickListener

            if (!validateForm()) {
                return@setOnClickListener
            }

            isSaving = true
            buttonSaveActivity.isEnabled = false

            if (selectedImageUri != null) {
                uploadImageAndSaveData()
            } else {
                saveActivityData(imageUrl = null)
            }
        }

        buttonSelectDate.setOnClickListener {
            val calendar = Calendar.getInstance()
            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH)
            val day = calendar.get(Calendar.DAY_OF_MONTH)

            val datePickerDialog = DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
                selectedDate = getString(R.string.date_format, selectedDay, selectedMonth + 1, selectedYear)
                textSelectedDate.text = getString(R.string.date_string, selectedDate)
            }, year, month, day)

            // Imposta la data minima selezionabile: oggi
            datePickerDialog.datePicker.minDate = calendar.timeInMillis

            datePickerDialog.show()
        }

        setupTextWatchers()
    }

    private fun setupTextWatchers() {
        editTitle.addTextChangedListener(createTextWatcher())
        editDescription.addTextChangedListener(createTextWatcher())
        // Aggiungi TextWatcher alle sottoattività esistenti
        for (i in 0 until subtaskContainer.childCount) {
            addTextWatcherToSubtask(i)
        }
    }

    private fun createTextWatcher(): TextWatcher {
        return object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                checkSaveButtonState()
            }
        }
    }

    private fun checkSaveButtonState() {
        buttonSaveActivity.isEnabled = isFormValid()
        buttonSaveActivity.alpha = if (isFormValid()) 1.0f else 0.5f
    }

    private fun validateForm(): Boolean {
        if(!isFormValid()) {
            showValidationErrors()
            return false
        }
        return true
    }

    private fun isFormValid(): Boolean {
        return editTitle.text.toString().trim().isNotEmpty() &&
                selectedUserId != null &&
                editDescription.text.toString().trim().isNotEmpty() &&
                hasAtLeastOneSubtask()
    }

    private fun showValidationErrors() {
        when {
            editTitle.text.toString().trim().isEmpty() ->
                Toast.makeText(this, "Inserisci un titolo", Toast.LENGTH_SHORT).show()
            selectedUserId == null ->
                Toast.makeText(this, "Seleziona un utente", Toast.LENGTH_SHORT).show()
            editDescription.text.toString().trim().isEmpty() ->
                Toast.makeText(this, "Inserisci una descrizione", Toast.LENGTH_SHORT).show()
            !hasAtLeastOneSubtask() ->
                Toast.makeText(this, "Inserisci almeno una sottoattività", Toast.LENGTH_SHORT).show()
        }
    }

    private fun hasAtLeastOneSubtask(): Boolean {
        for (i in 0 until subtaskContainer.childCount) {
            val view = subtaskContainer.getChildAt(i)
            val editSubtask = view.findViewById<EditText>(R.id.editSubtask)
            val text = editSubtask.text.toString().trim()

            if (text.isNotEmpty()) {
                return true
            }
        }
        return false
    }

    private fun pickImageFromGallery() {
        imagePickerLauncher.launch("image/*")
    }

    private fun addSubtaskField() {
        val inflater = LayoutInflater.from(this)
        val subtaskView = inflater.inflate(R.layout.item_subtask_input, subtaskContainer, false)

        val index = subtaskContainer.childCount

        val checkbox = subtaskView.findViewById<CheckBox>(R.id.checkboxParallelSubtask)
        checkbox.buttonTintList = ContextCompat.getColorStateList(this, R.color.checkbox_tint)
        checkbox.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                Toast.makeText(this, "Questa attività verrà svolta in parallelo", Toast.LENGTH_SHORT).show()
            }
        }

        val imageButton = subtaskView.findViewById<ImageButton>(R.id.buttonPickSubtaskImage)
        imageButton.setOnClickListener {
            currentImageRequestIndex = index
            subtaskImageData.putIfAbsent(index, Pair(null, imageButton)) // salva riferimento al bottone
            subtaskImagePickerLauncher.launch("image/*")
        }

        val locationButton = subtaskView.findViewById<ImageButton>(R.id.buttonPickSubtaskLocation)
        locationButton.setOnClickListener {
            val builder = AlertDialog.Builder(this)
            builder.setTitle("Richiesta posizione")
            builder.setMessage("Vuoi richiedere la posizione per questa sotto-attività?")
            builder.setPositiveButton("Sì") { _, _ ->
                subtaskRequireLocation[index] = true
                locationButton.setColorFilter(ContextCompat.getColor(this, R.color.green))
                Toast.makeText(this, "La sotto-attività richiederà la posizione", Toast.LENGTH_SHORT).show()
            }
            builder.setNegativeButton("No") { _, _ ->
                subtaskRequireLocation[index] = false
                locationButton.clearColorFilter()
                Toast.makeText(this, "La sotto-attività non richiederà la posizione", Toast.LENGTH_SHORT).show()
            }
            builder.show()
        }

        val editSubtask = subtaskView.findViewById<EditText>(R.id.editSubtask)
        editSubtask.addTextChangedListener(createTextWatcher())
        subtaskContainer.addView(subtaskView)
    }

    private fun addTextWatcherToSubtask(index: Int) {
        val view = subtaskContainer.getChildAt(index)
        val editSubtask = view.findViewById<EditText>(R.id.editSubtask)
        editSubtask.addTextChangedListener(createTextWatcher())
    }

    private fun uploadImageAndSaveData() {
        val fileUri = selectedImageUri

        if (fileUri == null) {
            // Nessuna immagine: salva direttamente
            saveActivityData(imageUrl = null)
            return
        }

        val fileRef = storage.reference.child("activity_images/${UUID.randomUUID()}.jpg")

        fileRef.putFile(fileUri)
            .addOnSuccessListener {
                fileRef.downloadUrl
                    .addOnSuccessListener { uri ->
                        saveActivityData(imageUrl = uri.toString())
                    }
                    .addOnFailureListener {
                        isSaving = false
                        buttonSaveActivity.isEnabled = true
                        Toast.makeText(this, "Errore ottenendo l'URL dell'immagine", Toast.LENGTH_SHORT).show()
                    }
            }
            .addOnFailureListener {
                isSaving = false
                buttonSaveActivity.isEnabled = true
                Toast.makeText(this, "Errore durante l'upload dell'immagine", Toast.LENGTH_SHORT).show()
            }
    }

    private fun saveActivityData(imageUrl: String?) {
        if(validateForm()){
            val activityData = hashMapOf(
                "title" to editTitle.text.toString().trim(),
                "description" to editDescription.text.toString().trim(),
                "caregiverId" to currentUser?.email,
                "userId" to selectedUserId,
                "scheduledDate" to selectedDate,
                "isCompleted" to false,
                "imageUrl" to imageUrl,
                "startTime" to com.google.firebase.Timestamp.now(),
                "endTime" to ""
            )
            if(activityData["scheduledDate"] != null){
                activityData["deadlineNotificationSent"] = false
            }
            db.collection("activities")
                .add(activityData)
                .addOnSuccessListener { activityRef ->
                    saveSubtasks(activityRef.id)
                }
                .addOnFailureListener {
                    Toast.makeText(this, "Errore nel salvataggio dell'attività", Toast.LENGTH_SHORT).show()
                }
        }
    }

    private fun saveSubtasks(activityId: String) {
        val imageUploadTasks = mutableListOf<com.google.android.gms.tasks.Task<Uri>>()
        val subtaskDataList = mutableListOf<Pair<Map<String, Any>, Int>>() // Per tenere traccia dell'index

        for (i in 0 until subtaskContainer.childCount) {
            val view = subtaskContainer.getChildAt(i)
            val editSubtask = view.findViewById<EditText>(R.id.editSubtask)
            val checkbox = view.findViewById<CheckBox>(R.id.checkboxParallelSubtask)
            val text = editSubtask.text.toString().trim()

            if (text.isNotEmpty()) {
                val baseData = hashMapOf<String,Any>(
                    "description" to text,
                    "parallel" to checkbox.isChecked,
                    "isCompleted" to false,
                    "activityId" to activityId,
                    "startTime" to com.google.firebase.Timestamp.now(),
                    "endTime" to ""
                )

                val requireLocation = subtaskRequireLocation[i] ?: false
                baseData["requireLocation"] = requireLocation

                subtaskDataList.add(Pair(baseData, i))

                val (uri, _) = subtaskImageData[i] ?: Pair(null, null)
                if (uri != null) {
                    val fileRef = storage.reference.child("subtasks_images/${UUID.randomUUID()}.jpg")
                    val uploadTask = fileRef.putFile(uri).continueWithTask { task ->
                        if (!task.isSuccessful) throw task.exception ?: Exception("Upload fallito")
                        fileRef.downloadUrl
                    }
                    imageUploadTasks.add(uploadTask)
                } else {
                    imageUploadTasks.add(com.google.android.gms.tasks.Tasks.forResult(null))
                }
            }
        }

        com.google.android.gms.tasks.Tasks.whenAllComplete(imageUploadTasks)
            .addOnSuccessListener { results ->
                val batch = db.batch()
                for ((index, result) in results.withIndex()) {
                    val (originalData, _) = subtaskDataList[index]
                    val data = originalData.toMutableMap()

                    val downloadUri = result.result as? Uri
                    if (downloadUri != null) {
                        data["imageUrl"] = downloadUri.toString()
                    }

                    val ref = db.collection("subtasks").document()
                    batch.set(ref, data)
                }

                batch.commit()
                    .addOnSuccessListener {
                        isSaving = false
                        Toast.makeText(this, "Attività e sotto-attività salvate", Toast.LENGTH_SHORT).show()
                        addNotification(selectedUserId,"Ti è stata assegnata una nuova attività: ${editTitle.text.toString().trim()}")
                        startActivity(Intent(this, HomeCaregiver::class.java))
                    }
                    .addOnFailureListener {
                        isSaving = false
                        buttonSaveActivity.isEnabled = true
                        Toast.makeText(this, "Errore nel salvataggio delle sotto-attività", Toast.LENGTH_SHORT).show()
                    }
            }
    }

    private fun addNotification(userId:String?,body:String){
        val notification = hashMapOf(
            "userId" to userId,
            "title" to "Nuova attività assegnata",
            "body" to body,
            "read" to false,
            "timestamp" to com.google.firebase.Timestamp.now()
        )
        db.collection("notifications")
            .add(notification)
            .addOnSuccessListener {
                Log.d("Notifications", "Notifica aggiunta con successo")
            }
            .addOnFailureListener{
                Log.e("Notifications", "Errore durante l'aggiunta della notifica: ${it.message}")
            }
    }


}