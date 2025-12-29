package com.project.byyourside.ui.auth

import android.content.ContentValues.TAG
import android.content.Intent
import android.os.Bundle
import android.widget.RadioButton
import android.util.Log
import android.util.Patterns
import android.widget.Button
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.firestore
import androidx.core.content.ContextCompat
import com.project.byyourside.R

/**
 * Activity di registrazione.
 *
 * Permette all’utente di creare un account scegliendo il tipo profilo:
 * - User
 * - Caregiver
 *
 * Flusso:
 * 1) Validazione campi (email, password, conferma password, nome, cognome, tipo utente)
 * 2) Creazione account Firebase Authentication tramite email/password
 * 3) Salvataggio dati profilo nella collection `users`
 * 4) Redirect alla schermata di login ([Login])
 *
 * Firestore:
 * - Collection `users` con campi: name, surname, email, userType
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class Registration: AppCompatActivity() {

    //Istanza FirebaseAuth usata per creare l’account email/password.
    private lateinit var auth: FirebaseAuth
    private var db = Firebase.firestore

    /**
     * Inizializza layout, stile dei RadioButton e listener dei pulsanti:
     * - Register: avvia la registrazione
     * - GoToLogin: naviga alla schermata di login
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_registration)

        // Collega il radio_selector ai RadioButton
        val userRadio = findViewById<RadioButton>(R.id.User)
        val caregiverRadio = findViewById<RadioButton>(R.id.Caregiver)

        userRadio.buttonTintList = ContextCompat.getColorStateList(this, R.color.radio_selector)
        caregiverRadio.buttonTintList = ContextCompat.getColorStateList(this,
            R.color.radio_selector
        )

        auth = FirebaseAuth.getInstance()

        val signUp = findViewById<Button>(R.id.Register)

        signUp.setOnClickListener {
            registerUser()
        }

        val goToLogin = findViewById<Button>(R.id.GoToLogin)
        goToLogin.setOnClickListener {
            startActivity(Intent(this, Login::class.java))
        }
    }

    /**
     * Valida i campi del form e crea l’utente su Firebase Authentication.
     *
     * Validazioni:
     * - email non vuota e formato valido
     * - password non vuota
     * - password == conferma password
     * - nome e cognome non vuoti
     * - tipo utente selezionato (RadioGroup)
     *
     * Se la creazione dell’account su Auth va a buon fine, salva anche i dati utente su Firestore.
     */
    private fun registerUser() {
        val email = findViewById<EditText>(R.id.Email)
        val password = findViewById<EditText>(R.id.Password)
        val passwordConfirm = findViewById<EditText>(R.id.ConfirmPassword)
        val name = findViewById<EditText>(R.id.Name)
        val surname = findViewById<EditText>(R.id.Surname)
        val userTypeGroup = findViewById<RadioGroup>(R.id.UserType)

        if (email.text.toString().isEmpty()) {
            email.error = getString(R.string.errorEmail)
            email.requestFocus()
            return
        }

        if (password.text.toString().isEmpty()) {
            password.error = getString(R.string.errorPassword)
            password.requestFocus()
            return
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email.text.toString()).matches()) {
            password.error = getString(R.string.errorMatchEmail)
            password.requestFocus()
            return
        }

        if(password.text.toString() != passwordConfirm.text.toString()){
            passwordConfirm.error = getString(R.string.errorConfirmPassword)
            passwordConfirm.requestFocus()
            return
        }

        if(name.text.toString().isEmpty()){
            name.error = getString(R.string.errorName)
            name.requestFocus()
            return
        }

        if(surname.text.toString().isEmpty()){
            name.error = getString(R.string.errorSurname)
            name.requestFocus()
            return
        }

        val selectedUserTypeId = userTypeGroup.checkedRadioButtonId
        if(selectedUserTypeId == -1){
            Toast.makeText(this, getString(R.string.errorUserType), Toast.LENGTH_SHORT).show()
            return
        }
        val userType = findViewById<RadioButton>(selectedUserTypeId)


        auth.createUserWithEmailAndPassword(email.text.toString(),password.text.toString()).addOnCompleteListener(this){
            task ->
            if(task.isSuccessful){
                createUser(name.text.toString(),surname.text.toString(),email.text.toString(),userType.text.toString())
            }else{
                Toast.makeText(this, getString(R.string.errorRegistration), Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * Salva su Firestore i dati e il ruolo dell’utente appena creato.
     *
     * Salva nella collection `users` un documento con:
     * - name
     * - surname
     * - email
     * - userType
     *
     * Al termine (successo) naviga alla schermata [Login].
     *
     * @param name nome inserito nel form
     * @param surname cognome inserito nel form
     * @param email email usata per registrazione
     * @param userType tipo profilo selezionato (User/Caregiver)
     */
    private fun createUser(name: String, surname: String, email: String, userType: String){

        val user = hashMapOf(
            "name" to name,
            "surname" to surname,
            "email" to email,
            "userType" to userType
        )
        db.collection("users").add(user).addOnCompleteListener { documentReference ->
            Log.d(TAG,"Utente aggiungo con successo"+documentReference.result.id)
            startActivity(Intent(this, Login::class.java))
        }.addOnFailureListener { exception ->
            Log.w("Errore durante l'aggiunta dell'utente", exception)
        }
    }
}