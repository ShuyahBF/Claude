package com.ouoba.polleni.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ===== Éléments réutilisés par tous les écrans =====

/** Saisie secrète avec pictogramme œil : masquée par défaut. */
@Composable
fun ChampMotDePasse(valeur: String, surSaisie: (String) -> Unit, libelle: String) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        valeur, surSaisie, label = { Text(libelle) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (visible) "Masquer la saisie" else "Afficher la saisie")
            }
        },
    )
}

/** Champ de texte simple, avec pictogramme et exemple facultatifs. */
@Composable
fun Champ(
    valeur: String, surSaisie: (String) -> Unit, libelle: String, picto: ImageVector? = null,
    exemple: String = "", clavier: KeyboardType = KeyboardType.Text,
) = OutlinedTextField(
    valeur, surSaisie, label = { Text(libelle) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
    leadingIcon = picto?.let { { Icon(it, null) } },
    placeholder = if (exemple.isEmpty()) null else ({ Text(exemple) }),
    keyboardOptions = KeyboardOptions(keyboardType = clavier),
)

/** Liste déroulante pour une liste finie de valeurs. */
@Composable
fun <T> Liste(libelle: String, valeur: T, choix: List<T>, texte: (T) -> String, surChoix: (T) -> Unit, modifier: Modifier = Modifier.fillMaxWidth()) {
    var ouverte by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(libelle, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Box {
            OutlinedButton(onClick = { ouverte = true }, modifier = Modifier.fillMaxWidth()) {
                Text(texte(valeur), Modifier.weight(1f))
                Icon(Icons.Filled.ArrowDropDown, null)
            }
            DropdownMenu(ouverte, { ouverte = false }) {
                choix.forEach { c -> DropdownMenuItem(text = { Text(texte(c)) }, onClick = { surChoix(c); ouverte = false }) }
            }
        }
    }
}

/** Case à cocher avec son texte (toute la ligne réagit au doigt). */
@Composable
fun Coche(texte: String, valeur: Boolean, surChoix: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().clickable { surChoix(!valeur) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(valeur, surChoix)
        Text(texte)
    }

/** Fenêtre de création ou de modification : bandeau avec pictogramme, champs, pied avec les boutons. */
@Composable
fun Fenetre(
    titre: String, picto: ImageVector, fermer: () -> Unit, valider: (() -> Unit)? = null,
    modifie: Boolean = false, contenu: @Composable ColumnScope.() -> Unit,
) = AlertDialog(
    onDismissRequest = fermer,
    title = {
        Row(Modifier.fillMaxWidth().background(Marine, MaterialTheme.shapes.medium).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(picto, null, tint = Miel)
            Spacer(Modifier.width(10.dp))
            Text(titre, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            contenu()
            if (modifie) Text("Modifié, non enregistré", color = Color(0xFF9A6200), fontSize = 12.sp)
        }
    },
    confirmButton = { if (valider != null) Button(onClick = valider) { Text("Enregistrer") } },
    dismissButton = { TextButton(onClick = fermer) { Text("Fermer") } },
)
