"""Messages de validation EN FRANÇAIS (web 184, propriétaire 09/12/2026 : « Toujours de l'anglais dans le message d'erreur »).

En résumé (pour un développeur WinDev) : quand une donnée envoyée au serveur ne respecte pas le modèle (liste trop
longue, champ manquant, texte trop court…), FastAPI/Pydantic répond 422 avec un message ANGLAIS, par exemple
« List should have at most 8 items after validation, not 18 ». Ce module traduit chaque erreur d'après son TYPE
(stable, contrairement au texte) et le nom du champ ; le format de la réponse ne change pas (liste {loc, msg, type}),
donc le site et les anciennes versions de l'application l'affichent sans modification.
Logique PURE (aucun accès réseau ni base) : testée par tests/test_messages_validation.py.
"""
from __future__ import annotations

from typing import Any, Dict, Iterable, List

# Noms de champs lisibles (les autres restent tels quels)
CHAMPS = {
    "elements": "SMS choisis", "telephone": "numéro de téléphone", "texte": "texte", "adresse": "expéditeur",
    "image": "image", "intitule": "intitulé", "email": "adresse e-mail", "mot_de_passe": "mot de passe",
    "nom": "nom", "prenom": "prénom", "montant": "montant", "quand": "date",
}


def _nombre(n: Any, singulier: str, pluriel: str) -> str:
    """« 1 élément », « 8 éléments »."""
    try:
        return f"{n} {singulier if int(n) <= 1 else pluriel}"
    except (TypeError, ValueError):
        return f"{n} {pluriel}"


def traduire(erreur: Dict[str, Any]) -> str:
    """Message français d'UNE erreur Pydantic v2 ({type, loc, msg, input, ctx})."""
    t = str(erreur.get("type") or "")
    ctx = erreur.get("ctx") or {}
    recu = erreur.get("input")
    taille = len(recu) if isinstance(recu, (list, tuple, str, dict)) else None
    if t == "too_long":            # liste trop longue
        return f"{_nombre(ctx.get('max_length'), 'élément', 'éléments')} au maximum" + (f", {taille} reçus" if taille is not None else "")
    if t == "too_short":
        return f"{_nombre(ctx.get('min_length'), 'élément', 'éléments')} au minimum" + (f", {taille} reçu(s)" if taille is not None else "")
    if t == "string_too_long":
        return f"{_nombre(ctx.get('max_length'), 'caractère', 'caractères')} au maximum"
    if t == "string_too_short":
        return "champ obligatoire" if ctx.get("min_length") == 1 else f"{_nombre(ctx.get('min_length'), 'caractère', 'caractères')} au minimum"
    if t == "missing":
        return "champ obligatoire manquant"
    if t in ("greater_than_equal", "greater_than"):
        borne = ctx.get("ge", ctx.get("gt"))
        return f"doit être {'supérieur ou égal' if t == 'greater_than_equal' else 'supérieur'} à {borne}"
    if t in ("less_than_equal", "less_than"):
        borne = ctx.get("le", ctx.get("lt"))
        return f"doit être {'inférieur ou égal' if t == 'less_than_equal' else 'inférieur'} à {borne}"
    if t in ("int_parsing", "int_type", "int_from_float"):
        return "nombre entier attendu"
    if t in ("float_parsing", "float_type", "decimal_parsing"):
        return "nombre attendu"
    if t in ("string_type",):
        return "texte attendu"
    if t in ("bool_parsing", "bool_type"):
        return "oui ou non attendu"
    if t in ("list_type",):
        return "liste attendue"
    if t in ("dict_type", "model_type", "model_attributes_type"):
        return "données mal formées"
    if t == "json_invalid":
        return "données illisibles (JSON invalide)"
    if t in ("enum", "literal_error"):
        return "valeur non autorisée"
    if t == "string_pattern_mismatch":
        return "format invalide"
    if t == "value_error":
        # Message écrit par nos propres validateurs (déjà en français) : on retire le préfixe anglais
        msg = str(erreur.get("msg") or "")
        return msg.removeprefix("Value error, ").strip() or "valeur refusée"
    if t.startswith(("datetime", "date", "time")):
        return "date ou heure invalide"
    if t.startswith("url"):
        return "adresse web invalide"
    return "valeur refusée"


def _champ(loc: Iterable[Any]) -> List[Any]:
    """Emplacement lisible : « body » retiré, noms connus traduits, index de liste en n° (1, 2…)."""
    lisible: List[Any] = []
    for x in loc or ():
        if x == "body":
            continue
        lisible.append(f"n° {x + 1}" if isinstance(x, int) else CHAMPS.get(str(x), str(x)))
    return lisible


def erreurs_en_francais(erreurs: Iterable[Dict[str, Any]]) -> List[Dict[str, Any]]:
    """Même liste que FastAPI (loc, msg, type), messages en français ; l'entrée envoyée n'est jamais recopiée."""
    return [{"loc": ["body", *_champ(e.get("loc"))] if (e.get("loc") or [None])[0] == "body" else _champ(e.get("loc")),
             "msg": traduire(e), "type": e.get("type")} for e in erreurs]
