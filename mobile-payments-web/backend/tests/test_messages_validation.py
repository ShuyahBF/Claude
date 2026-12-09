"""Web 184 — messages de validation (422) en français. Logique pure : aucune base, aucun réseau."""
from messages_validation import erreurs_en_francais, traduire


def test_liste_trop_longue():
    e = {"type": "too_long", "loc": ("body", "elements"), "msg": "List should have at most 8 items after validation, not 18",
         "input": list(range(18)), "ctx": {"field_type": "List", "max_length": 8, "actual_length": 18}}
    assert traduire(e) == "8 éléments au maximum, 18 reçus"
    sortie = erreurs_en_francais([e])
    assert sortie == [{"loc": ["body", "SMS choisis"], "msg": "8 éléments au maximum, 18 reçus", "type": "too_long"}]


def test_types_courants():
    assert traduire({"type": "missing"}) == "champ obligatoire manquant"
    assert traduire({"type": "string_too_short", "ctx": {"min_length": 1}}) == "champ obligatoire"
    assert traduire({"type": "string_too_short", "ctx": {"min_length": 6}}) == "6 caractères au minimum"
    assert traduire({"type": "string_too_long", "ctx": {"max_length": 40}}) == "40 caractères au maximum"
    assert traduire({"type": "greater_than_equal", "ctx": {"ge": 0}}) == "doit être supérieur ou égal à 0"
    assert traduire({"type": "int_parsing"}) == "nombre entier attendu"
    assert traduire({"type": "value_error", "msg": "Value error, Numéro invalide"}) == "Numéro invalide"
    assert traduire({"type": "type_inconnu_xyz"}) == "valeur refusée"


def test_emplacement_lisible_et_entree_jamais_recopiee():
    e = {"type": "string_too_long", "loc": ("body", "elements", 3, "texte"), "input": "secret 432 603 FCFA", "ctx": {"max_length": 2000}}
    sortie = erreurs_en_francais([e])[0]
    assert sortie["loc"] == ["body", "SMS choisis", "n° 4", "texte"]
    assert "input" not in sortie and "432" not in str(sortie)      # le texte envoyé (solde…) n'est jamais renvoyé
