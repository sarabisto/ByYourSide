package com.project.byyourside.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.project.byyourside.R

/**
 * Activity per il cambio password dell’utente autenticato.
 *
 * Funzionalità:
 * - Permette di inserire password corrente, nuova password e conferma nuova password
 * - Esegue validazioni di base (campi vuoti, lunghezza minima, match conferma)
 * - Esegue la re-autenticazione dell’utente tramite [EmailAuthProvider]
 * - Aggiorna la password su Firebase Authentication
 * - Dopo aggiornamento riuscito:
 *   - revoca i token di sessione tramite Cloud Function `revokeTokens`
 *   - esegue logout forzato
 *   - reindirizza a [Login] chiedendo di rieffettuare il login
 *
 * Note:
 * - La revoca token serve a invalidare eventuali sessioni ancora attive su altri device.
 * - Se non è disponibile l’UID dopo l’update, viene comunque forzato logout e redirect a Login.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class ChangePasswordActivity : AppCompatActivity() {

    private val auth by lazy { FirebaseAuth.getInstance() }

    /**
     * Inizializza layout, riferimenti UI e callback dei pulsanti.
     * La logica principale è contenuta nella funzione locale `submit()`.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_change_password)

        val etCurrent = findViewById<TextInputEditText>(R.id.etCurrentPassword)
        val etNew = findViewById<TextInputEditText>(R.id.etNewPassword)
        val etConfirm = findViewById<TextInputEditText>(R.id.etConfirmPassword)
        val btnSave = findViewById<MaterialButton>(R.id.btnSave)
        val btnCancel = findViewById<MaterialButton>(R.id.btnCancel)

        /**
         * Valida gli input, re-autentica l’utente e aggiorna la password.
         * Se l’update va a buon fine, revoca i token e forza il re-login.
         */
        fun submit() {
            val user = auth.currentUser
            val current = etCurrent.text?.toString()?.trim().orEmpty()
            val newPass = etNew.text?.toString()?.trim().orEmpty()
            val confirm = etConfirm.text?.toString()?.trim().orEmpty()

            if (user == null) {
                Toast.makeText(this, getString(R.string.err_no_logged_user), Toast.LENGTH_SHORT).show()
                return
            }
            if (current.isEmpty() || newPass.isEmpty() || confirm.isEmpty()) {
                Toast.makeText(this, getString(R.string.err_fill_all_fields), Toast.LENGTH_SHORT).show()
                return
            }
            if (newPass.length < 6) {
                Toast.makeText(this, getString(R.string.err_new_password_short), Toast.LENGTH_SHORT).show()
                return
            }
            if (newPass != confirm) {
                Toast.makeText(this, getString(R.string.err_passwords_not_match), Toast.LENGTH_SHORT).show()
                return
            }

            val email = user.email
            if (email.isNullOrEmpty()) {
                Toast.makeText(this, getString(R.string.err_not_email_account), Toast.LENGTH_SHORT).show()
                return
            }

            // Re-authentication richiesta da Firebase per aggiornare credenziali sensibili
            val credential = EmailAuthProvider.getCredential(email, current)
            user.reauthenticate(credential).addOnCompleteListener { reauth ->
                if (!reauth.isSuccessful) {
                    Toast.makeText(this, getString(R.string.err_wrong_current_password), Toast.LENGTH_SHORT).show()
                    return@addOnCompleteListener
                }
                user.updatePassword(newPass).addOnCompleteListener { upd ->
                    if (upd.isSuccessful) {
                        val userNow = FirebaseAuth.getInstance().currentUser
                        val uid = userNow?.uid ?: run {
                            FirebaseAuth.getInstance().signOut()
                            Toast.makeText(this, getString(R.string.msg_password_updated_relogin), Toast.LENGTH_SHORT).show()
                            startActivity(Intent(this, Login::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                            })
                            finish()
                            return@addOnCompleteListener
                        }

                        com.google.firebase.functions.FirebaseFunctions.getInstance("europe-west1")
                            .getHttpsCallable("revokeTokens")
                            .call(hashMapOf("uid" to uid))
                            .addOnCompleteListener {
                                FirebaseAuth.getInstance().signOut()
                                Toast.makeText(this, getString(R.string.msg_password_updated_relogin), Toast.LENGTH_SHORT).show()
                                startActivity(Intent(this, Login::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                                })
                                finish()
                            }
                    } else {
                        Toast.makeText(this, getString(R.string.err_password_update_generic, upd.exception?.localizedMessage ?: ""), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

        btnSave.setOnClickListener { submit() }
        etConfirm.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) { submit(); true } else false
        }
        btnCancel.setOnClickListener { finish() }
    }
}