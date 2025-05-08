package com.project.byyourside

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

    private var selectedImageUri: Uri? = null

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

        editTitle = findViewById(R.id.Title)
        editDescription = findViewById(R.id.Description)
        subtaskContainer = findViewById(R.id.subtaskContainer)
        buttonPickImage = findViewById(R.id.buttonPickImage)
        imagePreview = findViewById(R.id.imagePreview)
        buttonSaveActivity = findViewById(R.id.buttonSaveActivity)
        buttonAddSubtask = findViewById(R.id.buttonAddSubtask)

        repeat(3) { addSubtaskField() }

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
        val title = editTitle.text.toString().trim()
        val description = editDescription.text.toString().trim()

        if (title.isEmpty()) {
            Toast.makeText(this, "Inserisci un titolo", Toast.LENGTH_SHORT).show()
            return
        }

        val activityData = hashMapOf(
            "title" to title,
            "description" to description,
            "userId" to currentUser?.uid,
            "imageUrl" to imageUrl,
            "timestamp" to com.google.firebase.Timestamp.now()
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
                    "activityId" to activityId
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
                finish()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Errore nel salvataggio delle sotto-attività", Toast.LENGTH_SHORT).show()
            }
    }
}