package com.ouoba.polleni.portefeuille

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

// Le portefeuille a sa PROPRE base : la base de Pollen-i (cours, planning…) n'est pas modifiée.

/**
 * OPÉRATION DU PORTEFEUILLE : une dépense (course, facture…) ou une recette (salaire, vente…). Montants en FCFA, toujours positifs ;
 * le `genre` dit si c'est une dépense ou une recette. `portefeuille` = d'où vient / où va l'argent (espèces, Orange Money…).
 */
@Entity(tableName = "operations", indices = [Index("date")])
data class Operation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val genre: String,                  // « DEPENSE » ou « RECETTE »
    val date: String,                   // AAAA-MM-JJ
    val montant: Long,
    val tiers: String = "",             // marchand (dépense) ou source (recette)
    val categorie: String = "",
    val portefeuille: String = "Espèces",
    val note: String = "",
    val creeLe: Long = System.currentTimeMillis(),
    val modifieLe: Long = System.currentTimeMillis()
)

/** Ligne de détail d'une opération (un article d'un ticket de caisse, une course saisie à la main). `montant` = total de la ligne. */
@Entity(tableName = "lignes_operation", indices = [Index("operationId")])
data class LigneOperation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val operationId: Long,
    val libelle: String,
    val quantite: Double = 1.0,
    val montant: Long,
    /** Version 1.6 : ligne cochée (« dans le panier ») comme une liste de courses ; la liste a ainsi deux totaux (liste / cochés). */
    @androidx.room.ColumnInfo(defaultValue = "0") val coche: Boolean = false
)

/** Pièce justificative d'une opération : photo CHIFFRÉE du ticket ou de la facture, avec le texte lu par l'OCR (corrigeable). */
@Entity(tableName = "pieces_operation", indices = [Index("operationId")])
data class PieceOperation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val operationId: Long,
    val fichier: String,
    val texte: String = "",
    val ajouteLe: Long = System.currentTimeMillis()
)

data class NombrePieces(val operationId: Long, val n: Int)

@Dao
interface DaoMaison {
    // ---- Portefeuille : opérations, lignes de détail, pièces ----
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun ajouterOperation(o: Operation): Long
    @Update(onConflict = OnConflictStrategy.ABORT) suspend fun modifierOperation(o: Operation)
    @Query("DELETE FROM operations WHERE id = :id") suspend fun supprimerOperation(id: Long)
    @Query("SELECT * FROM operations WHERE id = :id") suspend fun operation(id: Long): Operation?
    @Query("SELECT * FROM operations WHERE id = :id") fun operationFlow(id: Long): Flow<Operation?>
    @Query("SELECT * FROM operations ORDER BY date DESC, id DESC") fun operations(): Flow<List<Operation>>
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun ajouterLigneOperation(l: LigneOperation): Long
    @Query("DELETE FROM lignes_operation WHERE operationId = :id") suspend fun supprimerLignesOperation(id: Long)
    @Query("SELECT * FROM lignes_operation WHERE operationId = :id ORDER BY id") fun lignesOperation(id: Long): Flow<List<LigneOperation>>
    @Query("SELECT * FROM lignes_operation WHERE operationId = :id ORDER BY id") suspend fun lignesOperationListe(id: Long): List<LigneOperation>
    /** Coche ou décoche une ligne de détail (liste de courses). */
    @Query("UPDATE lignes_operation SET coche = :coche WHERE id = :id") suspend fun cocherLigneOperation(id: Long, coche: Boolean)
    @Query("SELECT * FROM lignes_operation") fun toutesLignesOperation(): Flow<List<LigneOperation>>
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun ajouterPieceOperation(p: PieceOperation): Long
    @Update(onConflict = OnConflictStrategy.ABORT) suspend fun modifierPieceOperation(p: PieceOperation)
    @Query("DELETE FROM pieces_operation WHERE id = :id") suspend fun supprimerPieceOperation(id: Long)
    @Query("DELETE FROM pieces_operation WHERE operationId = :id") suspend fun supprimerPiecesOperation(id: Long)
    @Query("SELECT * FROM pieces_operation WHERE operationId = :id ORDER BY id") fun piecesOperation(id: Long): Flow<List<PieceOperation>>
    @Query("SELECT * FROM pieces_operation WHERE operationId = :id ORDER BY id") suspend fun piecesOperationListe(id: Long): List<PieceOperation>
    @Query("SELECT * FROM pieces_operation WHERE id = :id") suspend fun pieceOperation(id: Long): PieceOperation?
    @Query("SELECT operationId, COUNT(*) AS n FROM pieces_operation GROUP BY operationId") fun nombrePieces(): Flow<List<NombrePieces>>
}

@Database(entities = [Operation::class, LigneOperation::class, PieceOperation::class], version = 1, exportSchema = false)
abstract class BasePortefeuille : RoomDatabase() {
    abstract fun dao(): DaoMaison

    companion object {
        @Volatile private var instance: BasePortefeuille? = null
        fun de(c: Context): BasePortefeuille = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(c.applicationContext, BasePortefeuille::class.java, "portefeuille.db").build().also { instance = it }
        }
    }
}
