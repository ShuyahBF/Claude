package com.ouoba.polleni.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.ouoba.polleni.*
import com.ouoba.polleni.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Rouge clair, lisible sur la barre bleu marine. */
internal val RougeAdmin = Color(0xFFFF5252)

/** Icône du profil : rouge pour le super-administrateur ; petit logo Google si la session a été ouverte avec Google. */
@Composable
internal fun IconeProfil(picto: ImageVector, libelle: String, teinte: Color) {
    val c = LocalContext.current
    var admin by remember { mutableStateOf(Identite.etat(c).optBoolean("super_admin")) }
    var google by remember { mutableStateOf(CompteEnLigne.parGoogle(c)) }
    LaunchedEffect(Unit) {
        var connue: String? = null
        while (true) {
            // Nouvelle session (connexion, Google, déconnexion) : on redemande au serveur qui est connecté
            val session = CompteEnLigne.jeton(c) ?: ""
            if (session != connue) { connue = session; withContext(Dispatchers.IO) { Identite.actualiser(c) } }
            admin = Identite.etat(c).optBoolean("super_admin")
            google = CompteEnLigne.parGoogle(c)
            delay(2000)
        }
    }
    Box {
        Icon(picto, libelle + (if (admin) " (super-administrateur)" else "") + (if (google) " (connecté avec Google)" else ""),
            tint = if (admin) RougeAdmin else teinte)
        if (google) Box(Modifier.align(Alignment.BottomEnd).offset(x = 5.dp, y = 4.dp).size(13.dp).background(Color.White, CircleShape).padding(2.dp)) {
            Image(painterResource(R.drawable.logo_google), null, Modifier.fillMaxSize())
        }
    }
}
