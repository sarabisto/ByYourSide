package com.project.byyourside.ui.activities.detail

import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.project.byyourside.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL

/**
 * Activity dedicata alla visualizzazione a schermo intero di un'immagine remota.
 *
 * Viene utilizzata per mostrare:
 * - immagini associate alle attività
 * - immagini associate alle sotto-attività
 * - immagini di commenti (utente o caregiver)
 *
 * L'URL dell'immagine viene passato tramite Intent extra con chiave `"imageUrl"`.
 *
 * Caratteristiche principali:
 * - ImageView creata programmaticamente (nessun layout XML dedicato)
 * - sfondo nero per modalità fullscreen
 * - chiusura dell'activity con tap sull'immagine
 * - caricamento immagine asincrono tramite coroutine
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class FullscreenImageActivity : AppCompatActivity() {

    /**
     * Inizializza l'ImageView fullscreen e avvia il caricamento dell'immagine
     * se l'URL è presente nell'Intent.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ImageView creata dinamicamente per occupare tutto lo schermo
        val imageView = ImageView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.BLACK)
        }
        setContentView(imageView)

        val imageUrl = intent.getStringExtra("imageUrl")
        if (!imageUrl.isNullOrEmpty()) {
            loadImageFromUrl(imageUrl, imageView)
        }
        // Tap sull'immagine per uscire dalla modalità fullscreen
        imageView.setOnClickListener { finish() }
    }

    /**
     * Carica un'immagine da URL in background utilizzando coroutine.
     *
     * - Operazioni di rete su thread IO
     * - Aggiornamento UI su Main thread
     * - Timeout di connessione impostato per evitare blocchi
     *
     * @param url URL dell'immagine remota
     * @param imageView ImageView su cui impostare il bitmap caricato
     */
    private fun loadImageFromUrl(url: String, imageView: ImageView) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val connection = URL(url).openConnection()
                connection.connectTimeout = 5000
                connection.getInputStream().use { stream ->
                    val bitmap = BitmapFactory.decodeStream(stream)
                    withContext(Dispatchers.Main) {
                        if (bitmap != null) {
                            imageView.setImageBitmap(bitmap)
                        } else {
                            showError()
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    showError()
                }
            }
        }
    }

    /**
     * Mostra un messaggio di errore e chiude l'activity.
     *
     * Viene chiamata quando:
     * - il download dell'immagine fallisce
     * - il bitmap non è valido
     */
    private fun showError() {
        Toast.makeText(this, getString(R.string.err_load_image), Toast.LENGTH_SHORT).show()
        finish()
    }
}