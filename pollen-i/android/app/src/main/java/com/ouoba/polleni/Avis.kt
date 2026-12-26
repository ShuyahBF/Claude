package com.ouoba.polleni

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.widget.TextView
import android.widget.Toast

// ===== Les messages de l'application : texte NOIR sur fond BLANC uni (lisible partout, même au-dessus d'une fenêtre) =====
object Avis {
    fun montrer(contexte: Context, texte: CharSequence, long: Boolean = true) {
        val densite = contexte.resources.displayMetrics.density
        fun points(v: Int) = (v * densite).toInt()
        val bulle = TextView(contexte).apply {
            text = texte
            setTextColor(Color.BLACK)
            textSize = 15f
            maxWidth = points(340)
            setPadding(points(18), points(12), points(18), points(12))
            background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = points(14).toFloat(); setStroke(points(1), Color.rgb(0x9C, 0xA3, 0xAF)) }
        }
        // Une vue personnalisée reste permise pour une application affichée à l'écran
        @Suppress("DEPRECATION")
        Toast(contexte.applicationContext).apply {
            duration = if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
            view = bulle
        }.show()
    }
}
