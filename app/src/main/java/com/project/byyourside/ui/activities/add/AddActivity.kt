package com.project.byyourside.ui.activities.add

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
import com.google.firebase.Timestamp
import com.project.byyourside.R
import com.project.byyourside.ui.home.HomeCaregiver
import java.text.SimpleDateFormat

class AddActivity : AppCompatActivity() {

    private lateinit var editTitle: EditText
    private lateinit var editDescription: EditText
    private lateinit var subtaskContainer: LinearLayout
    private lateinit var buttonPickImage: Button
    private lateinit var imagePreview: ImageView
    private lateinit var buttonSaveActivity: Button
    private lateinit var buttonAddSubtask: ImageButton
    private lateinit var autoCompleteUser: AutoCompleteTextView
    private lateinit var textViewDate: TextView
    private lateinit var textViewTime: TextView
    private var selectedTime: String? = null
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

            Toast.makeText(this, getString(R.string.sub_image_selected_toast, currentImageRequestIndex + 1), Toast.LENGTH_SHORT).show()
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
        textViewDate = findViewById(R.id.textViewDate)
        textViewTime = findViewById(R.id.textViewTime)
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
                    else {
                        Toast.makeText(this, getString(R.string.err_no_associated_users), Toast.LENGTH_SHORT).show()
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

        textViewDate.setOnClickListener {
            val calendar = Calendar.getInstance()
            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH)
            val day = calendar.get(Calendar.DAY_OF_MONTH)

            val datePickerDialog = DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
                // Formattazione: 20/05/2024
                selectedDate = String.format(Locale.getDefault(), "%02d/%02d/%04d", selectedDay, selectedMonth + 1, selectedYear)

                // Aggiorna il testo della TextView
                textViewDate.text = selectedDate
                textViewDate.setTextColor(ContextCompat.getColor(this, R.color.black))

                selectedTime = null
                textViewTime.text = getString(R.string.timeSelection) // O il testo di default che preferisci
                textViewTime.setTextColor(ContextCompat.getColor(this, R.color.gray)) // O il colore di hint

                checkSaveButtonState()
            }, year, month, day)

            datePickerDialog.datePicker.minDate = System.currentTimeMillis() - 1000
            datePickerDialog.show()
        }

        textViewTime.setOnClickListener {
            if (selectedDate == null) {
                Toast.makeText(this, getString(R.string.err_select_date_first), Toast.LENGTH_SHORT).show()
                // O usa un toast semplice: Toast.makeText(this, "Seleziona prima una data", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val calendar = Calendar.getInstance()
            val hour = calendar.get(Calendar.HOUR_OF_DAY)
            val minute = calendar.get(Calendar.MINUTE)

            val timePickerDialog = android.app.TimePickerDialog(this, { _, selectedHour, selectedMinute ->
                if (isTimeValid(selectedHour, selectedMinute)) {
                    selectedTime = String.format(Locale.getDefault(), "%02d:%02d", selectedHour, selectedMinute)
                    textViewTime.text = selectedTime
                    textViewTime.setTextColor(ContextCompat.getColor(this, R.color.black))
                    checkSaveButtonState()
                } else { Toast.makeText(this, getString(R.string.err_time_in_past), Toast.LENGTH_SHORT).show()
                }
            }, hour, minute, true)

            timePickerDialog.show()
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
                hasAtLeastOneSubtask() &&
                selectedDate != null &&
                selectedTime != null

    }

    private fun showValidationErrors() {
        when {
            editTitle.text.toString().trim().isEmpty() ->
                Toast.makeText(this, getString(R.string.err_enter_title), Toast.LENGTH_SHORT).show()
            selectedUserId == null ->
                Toast.makeText(this, getString(R.string.err_select_user), Toast.LENGTH_SHORT).show()
            editDescription.text.toString().trim().isEmpty() ->
                Toast.makeText(this, getString(R.string.err_enter_description), Toast.LENGTH_SHORT).show()
            !hasAtLeastOneSubtask() ->
                Toast.makeText(this, getString(R.string.err_enter_at_least_one_subtask), Toast.LENGTH_SHORT).show()
            selectedDate == null ->
                Toast.makeText(this, getString(R.string.err_select_date), Toast.LENGTH_SHORT).show()
            selectedTime == null ->
                Toast.makeText(this, getString(R.string.err_select_time), Toast.LENGTH_SHORT).show()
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

        val checkbox = subtaskView.findViewById<CheckBox>(R.id.checkboxParallelSubtask)
        val imageButton = subtaskView.findViewById<ImageButton>(R.id.buttonPickSubtaskImage)
        val locationButton = subtaskView.findViewById<ImageButton>(R.id.buttonPickSubtaskLocation)
        val editSubtask = subtaskView.findViewById<EditText>(R.id.editSubtask)

        checkbox.buttonTintList = ContextCompat.getColorStateList(this, R.color.checkbox_tint)
        checkbox.isChecked = false

        // Listener dichiarato come object: possiamo usare "this" dentro per riattaccarlo
        val parallelListener = object : CompoundButton.OnCheckedChangeListener {
            override fun onCheckedChanged(buttonView: CompoundButton?, isChecked: Boolean) {
                val idx = subtaskContainer.indexOfChild(subtaskView)
                if (idx == -1) return

                if (isChecked) {
                    val isFirst = isFirstInNewParallelGroup(idx)
                    if (isFirst) {
                        val hasNext = hasNextSubtaskForParallelGroup(idx)
                        if (!hasNext) {
                            Toast.makeText(
                                this@AddActivity,
                                getString(R.string.parallel_group_need_next),
                                Toast.LENGTH_LONG
                            ).show()

                            checkbox.setOnCheckedChangeListener(null)
                            checkbox.isChecked = false
                            checkbox.setOnCheckedChangeListener(this)
                            return
                        }
                    }
                    Toast.makeText(this@AddActivity, getString(R.string.parallel_group_marked), Toast.LENGTH_SHORT).show()
                }

                updateSubtaskGroups()
            }
        }

        // assegna il listener al checkbox (listener già definito)
        checkbox.setOnCheckedChangeListener(parallelListener)

        // Gestione immagine sotto-attività (calcola indice dinamicamente)
        imageButton.setOnClickListener {
            val idx = subtaskContainer.indexOfChild(subtaskView)
            if (idx == -1) return@setOnClickListener
            currentImageRequestIndex = idx
            subtaskImageData.putIfAbsent(idx, Pair(null, imageButton))
            subtaskImagePickerLauncher.launch("image/*")
        }

        // Gestione richiesta posizione (calcola indice dinamicamente)
        locationButton.setOnClickListener {
            val idx = subtaskContainer.indexOfChild(subtaskView)
            if (idx == -1) return@setOnClickListener

            val builder = AlertDialog.Builder(this@AddActivity)
            builder.setTitle(R.string.location_request_title)
            builder.setMessage(R.string.location_request_message)
            builder.setPositiveButton(R.string.yes) { _, _ ->
                subtaskRequireLocation[idx] = true
                locationButton.setColorFilter(ContextCompat.getColor(this@AddActivity,
                    R.color.green
                ))
                Toast.makeText(this@AddActivity, getString(R.string.location_required_toast), Toast.LENGTH_SHORT).show()
            }
            builder.setNegativeButton(R.string.no) { _, _ ->
                subtaskRequireLocation[idx] = false
                locationButton.clearColorFilter()
                Toast.makeText(this@AddActivity, getString(R.string.location_not_required_toast), Toast.LENGTH_SHORT).show()
            }
            builder.show()
        }

        // TextWatcher per abilitare/disabilitare il salvataggio
        editSubtask.addTextChangedListener(createTextWatcher())

        // aggiungi la view al container alla fine
        subtaskContainer.addView(subtaskView)

        // aggiorna indicatori di gruppo
        updateSubtaskGroups()
    }

    private fun isFirstInNewParallelGroup(index: Int): Boolean {
        if (index == 0) return true // Prima sottoattività

        // Controlla la sottoattività precedente
        val previousView = subtaskContainer.getChildAt(index - 1)
        val previousCheckbox = previousView.findViewById<CheckBox>(R.id.checkboxParallelSubtask)
        val previousEditText = previousView.findViewById<EditText>(R.id.editSubtask)
        val previousText = previousEditText.text.toString().trim()

        // Se la precedente non è in parallelo o non ha testo, allora questa è la prima di un nuovo gruppo
        return !previousCheckbox.isChecked || previousText.isEmpty()
    }

    // NUOVO: Verifica se c'è una sottoattività successiva che può essere aggiunta al gruppo
    private fun hasNextSubtaskForParallelGroup(index: Int): Boolean {
        // Controlla se esiste già una sottoattività dopo questa
        if (index < subtaskContainer.childCount - 1) {
            val nextView = subtaskContainer.getChildAt(index + 1)
            val nextEditText = nextView.findViewById<EditText>(R.id.editSubtask)
            val nextText = nextEditText.text.toString().trim()
            return nextText.isNotEmpty() // Restituisce true se la successiva ha del testo
        }
        return false // Non ci sono sottoattività dopo
    }
    private fun updateSubtaskGroups() {
        val groups = mutableListOf<MutableList<Int>>()
        var currentGroup = mutableListOf<Int>()

        // Scansione di tutte le sotto-attività
        for (i in 0 until subtaskContainer.childCount) {
            val view = subtaskContainer.getChildAt(i)
            val checkbox = view.findViewById<CheckBox>(R.id.checkboxParallelSubtask)
            val editSubtask = view.findViewById<EditText>(R.id.editSubtask)
            val text = editSubtask.text.toString().trim()

            // Ignora le sotto-attività vuote
            if (text.isEmpty()) continue

            if (checkbox.isChecked) {
                // Se è in parallelo, aggiungila al gruppo corrente
                currentGroup.add(i)
            } else {
                // Se il gruppo corrente contiene elementi, chiudilo prima
                if (currentGroup.isNotEmpty()) {
                    groups.add(currentGroup)
                    currentGroup = mutableListOf()
                }
                // Aggiungi come sotto-attività sequenziale singola
                groups.add(mutableListOf(i))
            }
        }

        // Chiudi l’ultimo gruppo se necessario
        if (currentGroup.isNotEmpty()) {
            groups.add(currentGroup)
        }

        // Aggiorna la UI: solo etichette visive
        for ((groupIndex, group) in groups.withIndex()) {
            for (subtaskIndex in group) {
                val view = subtaskContainer.getChildAt(subtaskIndex)
                val groupIndicator = view.findViewById<TextView>(R.id.groupIndicator)

                if (group.size > 1) {
                    groupIndicator.text = getString(R.string.group_label, groupIndex + 1)
                    groupIndicator.setTextColor(ContextCompat.getColor(this, R.color.darkBrown))
                } else {
                    groupIndicator.setText(R.string.sequential_label)
                    groupIndicator.setTextColor(ContextCompat.getColor(this, R.color.gray))
                }
            }
        }
    }


    private fun addTextWatcherToSubtask(index: Int) {
        val view = subtaskContainer.getChildAt(index)
        val editSubtask = view.findViewById<EditText>(R.id.editSubtask)
        editSubtask.addTextChangedListener(createTextWatcher())
    }

    private fun uploadImageAndSaveData() {
        val fileUri = selectedImageUri

        if (fileUri == null) {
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
                        Toast.makeText(this, getString(R.string.err_get_image_url), Toast.LENGTH_SHORT).show()                    }
            }
            .addOnFailureListener {
                isSaving = false
                buttonSaveActivity.isEnabled = true
                Toast.makeText(this, getString(R.string.err_upload_image), Toast.LENGTH_SHORT).show()            }
    }

    private fun saveActivityData(imageUrl: String?) {
        if (validateForm()) {
            val activityDocRef = db.collection("activities").document()
            val activityId = activityDocRef.id

            val activityData = hashMapOf(
                "id" to activityId,
                "title" to editTitle.text.toString().trim(),
                "description" to editDescription.text.toString().trim(),
                "caregiverId" to currentUser?.email,
                "userId" to selectedUserId,
                "scheduledDate" to selectedDate!!,
                "isCompleted" to false,
                "imageUrl" to imageUrl,
                "startTime" to selectedTime,
                "endTime" to null,
                "deadlineNotificationSent" to false
            )

            activityDocRef
                .set(activityData)
                .addOnSuccessListener {
                    saveSubtasks(activityId)
                }
                .addOnFailureListener {
                    Toast.makeText(this, getString(R.string.err_save_activity), Toast.LENGTH_SHORT).show()
                }
        }
    }

    private fun saveSubtasks(activityId: String) {
        val imageUploadTasks = mutableListOf<com.google.android.gms.tasks.Task<Uri>>()
        val subtaskDataList = mutableListOf<Pair<Map<String, Any?>, Int>>() // Per tenere traccia dell'index

        val groups = calculateSubtaskGroups()

        val activityStartTimestamp: Timestamp? = try {
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            val dateObj = sdf.parse("$selectedDate $selectedTime")
            if (dateObj != null) Timestamp(dateObj) else null
        } catch (e: Exception) {
            Log.e("SaveSubtasks", "Errore parsing data/ora: ${e.message}")
            null
        }

        for ((groupIndex, group) in groups.withIndex()) {
            for (subtaskIndex in group) {
                val view = subtaskContainer.getChildAt(subtaskIndex)
                val editSubtask = view.findViewById<EditText>(R.id.editSubtask)
                val checkbox = view.findViewById<CheckBox>(R.id.checkboxParallelSubtask)
                val text = editSubtask.text.toString().trim()

                if (text.isNotEmpty()) {
                    val startTimeValue = if (groupIndex == 0) {
                        activityStartTimestamp
                    } else {
                        null
                    }
                    val baseData = hashMapOf<String, Any?>(
                        "description" to text,
                        "parallel" to checkbox.isChecked,
                        "isCompleted" to false,
                        "activityId" to activityId,
                        "startTime" to startTimeValue,
                        "endTime" to null,
                        "groupOrder" to groupIndex, // Ordine dei gruppi tra loro
                        "groupId" to "group_${groupIndex}", // Stesso ID per tutte le subtasks del gruppo
                        "groupSize" to group.size // Quante subtasks ha il gruppo
                    )

                    val requireLocation = subtaskRequireLocation[subtaskIndex] ?: false
                    baseData["requireLocation"] = requireLocation

                    subtaskDataList.add(Pair(baseData, subtaskIndex))

                    val (uri, _) = subtaskImageData[subtaskIndex] ?: Pair(null, null)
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
                        Toast.makeText(this, getString(R.string.activity_and_subtasks_saved), Toast.LENGTH_SHORT).show()
                        addNotification(activityId)
                        startActivity(Intent(this, HomeCaregiver::class.java))
                    }
                    .addOnFailureListener {
                        isSaving = false
                        buttonSaveActivity.isEnabled = true
                        Toast.makeText(this, getString(R.string.err_save_subtasks), Toast.LENGTH_SHORT).show()                    }
            }
    }

    private fun calculateSubtaskGroups(): List<List<Int>> {
        val groups = mutableListOf<MutableList<Int>>()
        var currentGroup = mutableListOf<Int>()

        for (i in 0 until subtaskContainer.childCount) {
            val view = subtaskContainer.getChildAt(i)
            val checkbox = view.findViewById<CheckBox>(R.id.checkboxParallelSubtask)
            val editSubtask = view.findViewById<EditText>(R.id.editSubtask)
            val text = editSubtask.text.toString().trim()

            if (text.isNotEmpty()) {
                if (checkbox.isChecked) {
                    currentGroup.add(i)
                } else {
                    if (currentGroup.isNotEmpty()) {
                        groups.add(currentGroup)
                        currentGroup = mutableListOf()
                    }
                    groups.add(mutableListOf(i))
                }
            }
        }
        if (currentGroup.isNotEmpty()) {
            groups.add(currentGroup)
        }
        return groups
    }

    private fun addNotification(activityId: String){
        val titleText = editTitle.text.toString().trim()
        val notification = hashMapOf(
            "userId" to selectedUserId,
            "type" to "new_activity",
            "activityId" to activityId,
            "activityTitle" to titleText,
            "read" to false,
            "timestamp" to Timestamp.now()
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

    private fun isTimeValid(hour: Int, minute: Int): Boolean {
        if (selectedDate == null) return false

        // 1. Creiamo un calendario con la data e l'ora correnti
        val currentCalendar = Calendar.getInstance()

        // 2. Creiamo un calendario per la selezione dell'utente
        val targetCalendar = Calendar.getInstance()

        // Parsiamo la stringa della data (es. "20/05/2024")
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        val dateObj = sdf.parse(selectedDate!!)

        if (dateObj != null) {
            targetCalendar.time = dateObj
            targetCalendar.set(Calendar.HOUR_OF_DAY, hour)
            targetCalendar.set(Calendar.MINUTE, minute)
            targetCalendar.set(Calendar.SECOND, 0)
            targetCalendar.set(Calendar.MILLISECOND, 0)
        }
        return targetCalendar.timeInMillis >= (currentCalendar.timeInMillis - 60000)
    }
}