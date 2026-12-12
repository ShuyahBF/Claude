package com.ouoba.vigie

/**
 * RÈGLES DU STOCKAGE du mode autonome — calculs PURS (aucun accès au téléphone : testés par PolitiqueStockageTest).
 *
 * Pour un développeur WinDev : des procédures globales de calcul. On leur donne des nombres (espace réservé, espace utilisé,
 * place libre du support, seuil d'alerte) et elles rendent une décision :
 *  - le BILAN : capacité réelle, espace restant, pourcentage restant et niveau (OK, ALERTE, PLEIN) ;
 *  - les images à EFFACER pour faire de la place (les plus anciennes d'abord) ou parce qu'elles sont trop vieilles ;
 *  - s'il faut PRÉVENIR l'utilisateur (seulement quand le niveau s'aggrave : pas une notification à chaque image).
 */
object PolitiqueStockage {
    /** Un mégaoctet, en octets. */
    const val MO = 1024L * 1024L

    /** Place qu'on veut toujours pouvoir offrir à la prochaine image : en dessous, l'espace est considéré comme PLEIN. */
    const val PLACE_D_UNE_IMAGE = 512L * 1024L

    /** Réglages par défaut : 500 Mo réservés, alerte à 10 % restants, 30 jours de conservation. */
    const val QUOTA_MO_DEFAUT = 500
    const val SEUIL_PCT_DEFAUT = 10
    const val RETENTION_JOURS_DEFAUT = 30

    enum class Niveau(val code: String) { OK("ok"), ALERTE("alerte"), PLEIN("plein") }

    /** Bilan de l'espace : tout est en octets, sauf le pourcentage restant (0 à 100). */
    data class Bilan(val capacite: Long, val restant: Long, val restantPct: Int, val niveau: Niveau)

    /** Une image gardée : son numéro, sa taille en octets et sa date (millisecondes). */
    data class Image(val id: Long, val taille: Long, val date: Long)

    /**
     * Calcule le bilan.
     * La CAPACITÉ réelle est le plus petit de : l'espace réservé à Vigie, et ce que le support peut vraiment contenir
     * (ce que Vigie y occupe déjà + la place encore libre). Ainsi un téléphone presque plein limite Vigie même si
     * l'espace réservé est plus grand.
     *
     * @param quota       espace réservé à Vigie (octets)
     * @param utilise     espace déjà occupé par les images de Vigie (octets)
     * @param libreVolume place encore libre sur le support (mémoire interne ou carte SD), en octets
     * @param seuilPct    seuil d'alerte : pourcentage d'espace RESTANT en dessous duquel on prévient (ex. 10)
     */
    fun bilan(quota: Long, utilise: Long, libreVolume: Long, seuilPct: Int): Bilan {
        val occupe = utilise.coerceAtLeast(0)
        val capacite = minOf(quota.coerceAtLeast(0), occupe + libreVolume.coerceAtLeast(0))
        val restant = (capacite - occupe).coerceAtLeast(0)
        val pct = if (capacite > 0) ((restant * 100) / capacite).toInt() else 0
        val niveau = when {
            restant < PLACE_D_UNE_IMAGE -> Niveau.PLEIN
            pct <= seuilPct -> Niveau.ALERTE
            else -> Niveau.OK
        }
        return Bilan(capacite, restant, pct, niveau)
    }

    /**
     * Rend les numéros des images à effacer pour que `besoin` octets tiennent dans la capacité : les PLUS ANCIENNES d'abord,
     * et seulement ce qu'il faut. Liste vide si la place suffit déjà.
     * Rend null si c'est impossible même en effaçant tout (image plus grande que la capacité).
     */
    fun aEffacerPourFairePlace(images: List<Image>, capacite: Long, besoin: Long): List<Long>? {
        if (besoin > capacite) return null
        var occupe = images.sumOf { it.taille }
        val aEffacer = mutableListOf<Long>()
        for (image in images.sortedWith(compareBy({ it.date }, { it.id }))) {
            if (occupe + besoin <= capacite) break
            aEffacer += image.id
            occupe -= image.taille
        }
        return if (occupe + besoin <= capacite) aEffacer else null
    }

    /** Rend les numéros des images plus vieilles que la durée de conservation (0 jour = tout garder). */
    fun perimees(images: List<Image>, maintenant: Long, retentionJours: Int): List<Long> {
        if (retentionJours <= 0) return emptyList()
        val limite = maintenant - retentionJours * 24L * 3600L * 1000L
        return images.filter { it.date < limite }.map { it.id }
    }

    /** Faut-il prévenir l'utilisateur ? Oui seulement quand le niveau S'AGGRAVE (OK → ALERTE, ALERTE → PLEIN, OK → PLEIN). */
    fun alerteANotifier(precedent: Niveau, actuel: Niveau): Boolean = actuel.ordinal > precedent.ordinal
}

/**
 * FILTRE DES PASSAGES de visages (même règle que la passerelle) : une personne qui reste 30 secondes devant la caméra ne doit pas
 * remplir le stockage. On garde UNE image par « passage » :
 *  - un passage commence après 2 observations de suite avec au moins un visage (une fausse détection isolée ne compte pas) ;
 *  - il se termine après 3 observations de suite sans visage ;
 *  - deux images gardées sont espacées d'au moins `ecartMinMs` (60 secondes par défaut).
 * Classe pure (aucun accès au téléphone) : testée par PolitiqueStockageTest.
 */
class FiltrePassages(private val ecartMinMs: Long = 60_000L) {
    private var suiteAvec = 0            // observations de suite AVEC visage
    private var suiteSans = 0            // observations de suite SANS visage
    private var passageEnCours = false
    private var dernierGarde = Long.MIN_VALUE / 2

    /** Reçoit le nombre de visages vus à l'instant `maintenantMs` ; rend vrai s'il faut garder une image maintenant. */
    fun observer(visages: Int, maintenantMs: Long): Boolean {
        if (visages <= 0) {
            suiteAvec = 0
            suiteSans += 1
            if (suiteSans >= 3) passageEnCours = false
            return false
        }
        suiteSans = 0
        suiteAvec += 1
        if (suiteAvec < 2 || passageEnCours) return false
        passageEnCours = true
        if (maintenantMs - dernierGarde < ecartMinMs) return false
        dernierGarde = maintenantMs
        return true
    }
}
