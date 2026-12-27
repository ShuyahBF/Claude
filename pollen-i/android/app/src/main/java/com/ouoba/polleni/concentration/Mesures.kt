package com.ouoba.polleni.concentration

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Volume Internet restant relevé à chaque vérification, par carte SIM : petite base locale qui sert au graphique de consommation. */
class Mesures private constructor(c: Context) : SQLiteOpenHelper(c.applicationContext, "concentration.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE mesures (id INTEGER PRIMARY KEY AUTOINCREMENT, emplacement INTEGER NOT NULL, operateur TEXT NOT NULL, ms INTEGER NOT NULL, restantMo REAL NOT NULL)")
        db.execSQL("CREATE INDEX idx_mesures ON mesures(emplacement, ms)")
    }

    override fun onUpgrade(db: SQLiteDatabase, ancien: Int, nouveau: Int) = Unit

    companion object {
        @Volatile private var instance: Mesures? = null
        fun de(c: Context): Mesures = instance ?: synchronized(this) { instance ?: Mesures(c).also { instance = it } }
    }

    /** Enregistre un volume restant. Deux mesures identiques à moins d'une minute d'écart (double lecture : USSD puis SMS) ne sont gardées qu'une fois. */
    @Synchronized fun ajouterMesure(emplacement: Int, operateur: String, ms: Long, restantMo: Double) {
        readableDatabase.rawQuery("SELECT ms, restantMo FROM mesures WHERE emplacement = ? ORDER BY ms DESC LIMIT 1", arrayOf(emplacement.toString())).use {
            if (it.moveToFirst() && ms - it.getLong(0) in 0..60_000 && Math.abs(it.getDouble(1) - restantMo) < 0.5) return
        }
        writableDatabase.insert("mesures", null, ContentValues().apply { put("emplacement", emplacement); put("operateur", operateur); put("ms", ms); put("restantMo", restantMo) })
    }

    /** Mesures depuis cet instant (toutes les cartes), de la plus ancienne à la plus récente. */
    @Synchronized fun mesures(depuisMs: Long): List<Consommation.Mesure> =
        readableDatabase.rawQuery("SELECT emplacement, ms, restantMo FROM mesures WHERE ms >= ? ORDER BY ms", arrayOf(depuisMs.toString())).use { q ->
            buildList { while (q.moveToNext()) add(Consommation.Mesure(q.getInt(0), q.getLong(1), q.getDouble(2))) }
        }

    /** Nom d'opérateur de la dernière mesure de cet emplacement (libellé du graphique). */
    @Synchronized fun operateurDe(emplacement: Int): String =
        readableDatabase.rawQuery("SELECT operateur FROM mesures WHERE emplacement = ? ORDER BY ms DESC LIMIT 1", arrayOf(emplacement.toString())).use { if (it.moveToFirst()) it.getString(0) else "" }
}
