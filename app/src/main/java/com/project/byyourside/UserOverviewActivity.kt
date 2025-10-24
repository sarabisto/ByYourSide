package com.project.byyourside

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import com.google.firebase.firestore.FirebaseFirestore
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

class UserOverviewActivity : AppCompatActivity() {

    private val db by lazy { FirebaseFirestore.getInstance() }

    private lateinit var ivProfile: ImageView
    private lateinit var tvHeaderName: TextView
    private lateinit var tvHeaderEmail: TextView

    private lateinit var tvAssigned: TextView
    private lateinit var tvCompleted: TextView
    private lateinit var tvTodaySummary: TextView
    private lateinit var tvTodayMessage: TextView

    private lateinit var loader: ProgressBar

    private val fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    private var email = ""
    private var name = ""
    private var surname = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_user_overview)

        // ------- extras dal caregiver list -------
        email = intent.getStringExtra("email") ?: ""
        name = intent.getStringExtra("name") ?: ""
        surname = intent.getStringExtra("surname") ?: ""

        // ------- view refs -------
        ivProfile = findViewById(R.id.ivProfile)
        tvHeaderName = findViewById(R.id.tvHeaderName)
        tvHeaderEmail = findViewById(R.id.tvHeaderEmail)
        tvTodaySummary = findViewById(R.id.tvTodaySummary)
        tvTodayMessage = findViewById(R.id.tvTodayMessage)

        tvAssigned = findViewById(R.id.tvAssigned)
        tvCompleted = findViewById(R.id.tvCompleted)

        loader = findViewById(R.id.progress)

        // ------- header -------
        tvHeaderName.text = NameFormatter.fullName(name, surname)
        tvHeaderEmail.text = email
        ivProfile.setImageResource(R.drawable.person_circle)
        db.collection("users").whereEqualTo("email", email).limit(1).get()
            .addOnSuccessListener { qs ->
                val key = qs.documents.firstOrNull()?.getString("profileImageKey")
                ivProfile.setImageResource(ProfileIcons.fromKey(key))
            }

        // back
        findViewById<ImageButton>(R.id.btnBackUserOverview).setOnClickListener { finish() }

        // ------- click: Completate -------
        findViewById<View>(R.id.containerCompleted).setOnClickListener {
            startActivity(
                Intent(this, CompletedActivitiesActivity::class.java)
                    .putExtra("targetEmail", email)
            )
        }

        // ------- click: In corso -------
        findViewById<View>(R.id.containerAssigned).setOnClickListener {
            startActivity(
                Intent(this, AssignedActivitiesActivity::class.java)
                    .putExtra("targetEmail", email)
            )
        }

        // Unico pulsante: "Gestione tasks"
        findViewById<View>(R.id.btnManageTasks).setOnClickListener {
            startActivity(
                Intent(this, ManageTasksActivity::class.java)
                    .putExtra("targetEmail", email)
                    .putExtra("mode", "both")   // <— MOSTRA MODIFICA + ELIMINA
            )
        }

        // recap counters/streak/backlog
        loadRecap()
    }

    private data class Row(val dateStr: String, val completed: Boolean)

    private fun loadRecap() {
        loader.visibility = View.VISIBLE

        db.collection("activities")
            .whereEqualTo("userId", email)
            .get()
            .addOnSuccessListener { qs ->
                val rows = qs.documents.map {
                    Row(
                        dateStr = it.getString("scheduledDate") ?: "",
                        completed = it.getBoolean("isCompleted") ?: false
                    )
                }

                // Totali (lasciato invariato)
                val toDo = rows.count { !it.completed }
                val completed = rows.count { it.completed }
                tvAssigned.text = toDo.toString()
                tvCompleted.text = completed.toString()

                // ---- NUOVO: card "Attività di oggi" ----
                val todayStr = LocalDate.now().format(fmt) // "dd/MM/yyyy"
                val todayAll = rows.filter { it.dateStr == todayStr }
                val todayCompleted = todayAll.count { it.completed }
                val todayTotal = todayAll.size
                val todayTodo = todayAll.count { !it.completed }

                tvTodaySummary.text = "$todayCompleted / $todayTotal completate"
                tvTodayMessage.text = when {
                    todayTotal == 0 -> "Nessuna attività pianificata per oggi."
                    todayTodo == 0  -> "Tutte le attività di oggi sono completate!"
                    else            -> "Ancora $todayTodo da completare oggi."
                }

                loader.visibility = View.GONE
            }
            .addOnFailureListener {
                loader.visibility = View.GONE
                Toast.makeText(this, "Errore caricamento.", Toast.LENGTH_SHORT).show()
            }
    }

}