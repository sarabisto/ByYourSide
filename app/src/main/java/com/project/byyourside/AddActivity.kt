package com.project.byyourside

import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.util.*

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
    private val usersList = mutableListOf<Pair<String, String>>()

    private val imagePickerLauncher = registerForActivityResult(ActivityResultContracts.GetContent()){
        uri -> if(uri != null){
            selectedImageUri = uri
            imagePreview.setImageURI(selectedImageUri)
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
        }
    }

    private fun setupListeners(){
        buttonAddSubtask.setOnClickListener {
            addSubtaskField()
        }

        buttonPickImage.setOnClickListener {
            pickImageFromGallery()
        }

        buttonSaveActivity.setOnClickListener {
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
                selectedDate = String.format("%02d/%02d/%04d", selectedDay, selectedMonth + 1, selectedYear)
                textSelectedDate.text = "Data: $selectedDate"
            }, year, month, day)

            datePickerDialog.show()
        }
    }

    private fun validateForm(): Boolean {
        if(editTitle.text.toString().trim().isEmpty()){
            Toast.makeText(this, "Inserisci un titolo", Toast.LENGTH_SHORT).show()
            return false;
        }
        if(selectedUserId == null){
            Toast.makeText(this, "Seleziona un utente", Toast.LENGTH_SHORT).show()
            return false;
        }
        if(editDescription.text.toString().trim().isEmpty()){
            Toast.makeText(this, "Inserisci una descrizione", Toast.LENGTH_SHORT).show()
            return false;
        }
        return true;
    }

    private fun pickImageFromGallery() {
        imagePickerLauncher.launch("image/*")
    }

    private fun addSubtaskField() {
        val inflater = LayoutInflater.from(this)
        val subtaskView = inflater.inflate(R.layout.item_subtask_input, subtaskContainer, false)

        // TROVA la CheckBox dentro il layout della subtask
        val checkbox = subtaskView.findViewById<CheckBox>(R.id.checkboxParallelSubtask)

        // APPLICA il colore verde alla spunta, solo se selezionata
        checkbox.buttonTintList = ContextCompat.getColorStateList(this, R.color.checkbox_tint)

        checkbox.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                Toast.makeText(
                    this,
                    "Questa attività verrà svolta in parallelo",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        // AGGIUNGI la subtask al contenitore
        subtaskContainer.addView(subtaskView)
    }

    private fun uploadImageAndSaveData() {
        val fileUri = selectedImageUri ?: return
        val fileRef = storage.reference.child("activity_images/${UUID.randomUUID()}.jpg")

        fileRef.putFile(fileUri)
            .addOnSuccessListener {
                fileRef.downloadUrl.addOnSuccessListener { uri ->
                    saveActivityData(imageUrl = uri.toString())
                }
            }
            .addOnFailureListener {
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
                "imageUrl" to imageUrl,
                "startTime" to com.google.firebase.Timestamp.now(),
                "endTime" to ""
            )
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
        val subtasks = mutableListOf<Map<String, Any>>()

        for (i in 0 until subtaskContainer.childCount) {
            val view = subtaskContainer.getChildAt(i)
            val editSubtask = view.findViewById<EditText>(R.id.editSubtask)
            val checkbox = view.findViewById<CheckBox>(R.id.checkboxParallelSubtask)
            val text = editSubtask.text.toString().trim()

            if (text.isNotEmpty()) {
                val subtaskData = hashMapOf(
                    "description" to text,
                    "parallel" to checkbox.isChecked,
                    "isCompleted" to false,
                    "activityId" to activityId,
                    "startTime" to com.google.firebase.Timestamp.now(),
                    "endTime" to ""
                )
                subtasks.add(subtaskData)
            }
        }

        val batch = db.batch()
        for (task in subtasks) {
            val ref = db.collection("subtasks").document()
            batch.set(ref, task)
        }

        batch.commit()
            .addOnSuccessListener {
                Toast.makeText(this, "Attività salvata con successo", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, HomeCaregiver::class.java))
            }
            .addOnFailureListener {
                Toast.makeText(this, "Errore nel salvataggio delle sotto-attività", Toast.LENGTH_SHORT).show()
            }
    }
}