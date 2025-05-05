package com.project.byyourside

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.CompoundButtonCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.util.*

class AddActivity : AppCompatActivity() {

    private lateinit var editTitle: EditText
    private lateinit var editDescription: EditText
    private lateinit var radioGroupParallel: RadioGroup
    private lateinit var radioParallelYes: RadioButton
    private lateinit var radioParallelNo: RadioButton
    private lateinit var subtaskContainer: LinearLayout
    private lateinit var buttonPickImage: Button
    private lateinit var imagePreview: ImageView
    private lateinit var buttonSaveActivity: Button
    private lateinit var buttonAddSubtask: ImageButton

    private var selectedImageUri: Uri? = null
    private val PICK_IMAGE_REQUEST = 1001

    private val db = FirebaseFirestore.getInstance()
    private val storage = FirebaseStorage.getInstance()
    private val currentUser = FirebaseAuth.getInstance().currentUser

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_activity)

        editTitle = findViewById(R.id.Title)
        editDescription = findViewById(R.id.Description)
        radioGroupParallel = findViewById(R.id.radioGroupParallel)
        radioParallelYes = findViewById(R.id.radioParallelYes)
        radioParallelNo = findViewById(R.id.radioParallelNo)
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
        TODO("Not yet implemented")
    }

    private fun addSubtaskField() {
        val inflater = LayoutInflater.from(this)
        val subtaskView = inflater.inflate(R.layout.item_subtask_input, subtaskContainer, false)

        // TROVA la CheckBox dentro il layout della subtask
        val checkbox = subtaskView.findViewById<CheckBox>(R.id.checkboxParallelSubtask)

        // APPLICA il colore verde alla spunta, solo se selezionata
        CompoundButtonCompat.setButtonTintList(
            checkbox,
            ContextCompat.getColorStateList(this, R.color.checkbox_tint)
        )

        // AGGIUNGI la subtask al contenitore
        subtaskContainer.addView(subtaskView)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == PICK_IMAGE_REQUEST && resultCode == Activity.RESULT_OK && data != null) {
            selectedImageUri = data.data
            imagePreview.setImageURI(selectedImageUri)
        }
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
        val isParallel = radioGroupParallel.checkedRadioButtonId == R.id.radioParallelYes

        if (title.isEmpty()) {
            Toast.makeText(this, "Inserisci un titolo", Toast.LENGTH_SHORT).show()
            return
        }

        val activityData = hashMapOf(
            "title" to title,
            "description" to description,
            "userId" to currentUser?.uid,
            "parallel" to isParallel,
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