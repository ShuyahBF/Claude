# =============================================================================
# Vigie — export de la liste des protocoles et fabricants pour le « mode découverte »
# =============================================================================
# Le mode découverte (site sans passerelle, dans l'application Android) a besoin des
# MÊMES listes que le formulaire réel. Ce petit programme les écrit dans
# site/src/lib/demoReference.js. À relancer après toute modification de protocoles.py :
#     cd vigie-cameras/passerelle && python exporter_reference.py
# (un test vérifie que le fichier est à jour, pour ne jamais les laisser diverger).
import json
import os

import pilotage
import tuya
from protocoles import CONSEILS, FABRICANTS, PROTOCOLES

CHEMIN = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "site", "src", "lib", "demoReference.js")


def contenu() -> str:
    """Texte exact du fichier : un module JavaScript qui exporte les deux listes."""
    donnees = {"protocoles": PROTOCOLES, "fabricants": FABRICANTS, "conseils": CONSEILS, "pilotages": pilotage.TYPES, "centres_tuya": tuya.CENTRES,
               "detecteurs": {"visages": {"disponible": True, "message": ""}, "plaques": {"disponible": True, "message": ""}}}
    return ("// Fichier GÉNÉRÉ par passerelle/exporter_reference.py : ne pas modifier à la main.\n"
            f"export default {json.dumps(donnees, ensure_ascii=False, indent=1)};\n")


if __name__ == "__main__":
    with open(CHEMIN, "w", encoding="utf-8") as f:
        f.write(contenu())
    print("Écrit :", os.path.normpath(CHEMIN))
