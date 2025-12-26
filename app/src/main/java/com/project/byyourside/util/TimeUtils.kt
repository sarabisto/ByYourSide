package com.project.byyourside.util

import java.util.Locale

/**
 * Utility object per la gestione e formattazione del tempo.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
object TimeUtils {
    /**
     * Converte una durata in millisecondi in una stringa formattata.
     *
     * Il formato restituito dipende dalla durata:
     * - se la durata è maggiore o uguale a 1 ora: `hh mm ss`
     * - altrimenti: `mm ss`
     *
     * @param ms durata in millisecondi (può essere null)
     * @return stringa formattata della durata, localizzata secondo il dispositivo
     */
    fun formatDuration(ms: Long?): String {
        val total = (ms ?: 0L).coerceAtLeast(0L)
        val h = total / 3600000
        val m = (total % 3600000) / 60000
        val s = (total % 60000) / 1000
        return if (h > 0) String.format(Locale.getDefault(),"%02dh %02dm %02ds", h, m, s)
        else String.format(Locale.getDefault(),"%02dm %02ds", m, s)
    }
}