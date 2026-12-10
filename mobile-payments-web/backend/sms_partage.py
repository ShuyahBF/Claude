"""Partage de SMS de paiement par WhatsApp (propriétaire, 09/12/2026) — parties pures, testées sans réseau.

Pour un développeur WinDev : ce module contient les fonctions SANS accès à la base ni au réseau (équivalent d'une collection de procédures locales) :
  - biffer_solde : remplace le montant du SOLDE par « •••• » (le reste du SMS est gardé tel quel) ; même règle que le site (lib/partageSms.js) ;
  - message_texte : texte WhatsApp qui regroupe les SMS partagés avec leur numéro de partage.
Le serveur refait TOUJOURS la suppression du solde, même si le site l'a déjà faite (jamais de confiance aveugle envers le client).
"""
from __future__ import annotations

import re
from datetime import datetime, timezone
from typing import Iterable

# Nombre écrit à la française : « 432 603 », « 432603 », « 12,500.00 »… (même définition que lib/smsPaiements.js)
NOMBRE = r"(?:\d{1,3}(?:[   ]\d{3})+|\d+)(?:[.,]\d+)*"
# « solde », « nouveau solde », « solde actuel / disponible / est / après », « solde : », « solde de »… suivi du montant, puis de sa devise éventuelle
RE_SOLDE = re.compile(
    rf"((?:nouveau\s+|ancien\s+)?solde(?:\s+(?:actuel|disponible|est|apr[eè]s))?(?:\s*(?:est|:|de|=))*\s*)({NOMBRE})(\s*(?:fcfa|f\s?cfa|xof|cfa)(?![a-z]))?",
    re.IGNORECASE)
MASQUE = "••••"


def biffer_solde(texte: str) -> str:
    """Remplace le montant de chaque « solde » (et sa devise) par « •••• ». Le texte sans solde est rendu inchangé ; l'opération est répétable sans effet."""
    return RE_SOLDE.sub(lambda m: f"{m.group(1)}{MASQUE}", str(texte or ""))


def date_heure_fr(quand_ms: int) -> str:
    """Date et heure d'un SMS (millisecondes) à l'heure du Burkina Faso (UTC) : « 19/11/2026 18:22 »."""
    return datetime.fromtimestamp(int(quand_ms) / 1000, tz=timezone.utc).strftime("%d/%m/%Y %H:%M")


def message_texte(numero: str, origine: str, quand_partage: datetime, elements: Iterable[dict], debut: int = 1, partie: str = "",
                  adresse_verif: str = "") -> str:
    """Message WhatsApp qui regroupe les SMS partagés EN TEXTE (le solde est déjà biffé dans `texte`).
    Version 187 : `debut` = numéro du premier SMS de ce message, `partie` = « 2/3 » quand le partage tient en plusieurs messages."""
    lignes = [f"🧾 Preuve de paiement n° {numero}" + (f" ({partie})" if partie else ""),
              f"Partagée par {origine} via auRor le {quand_partage.strftime('%d/%m/%Y %H:%M')}", ""]
    for i, e in enumerate(elements, debut):
        lignes.append(f"{i}) {e['adresse']} · {date_heure_fr(e['quand'])}")
        lignes.append(f"« {e['texte']} »")
        if e.get("verif") and adresse_verif:
            # Version 188 : lien de vérification propre à CE SMS (preuve infalsifiable : le destinataire compare avec l'original)
            lignes.append(f"🔐 Vérifier : {adresse_verif}/v/{e['verif']}")
        lignes.append("")
    lignes.append("Les soldes ont été masqués avant l'envoi.")
    return "\n".join(lignes).strip()
