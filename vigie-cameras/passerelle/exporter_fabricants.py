# =============================================================================
# Vigie — fabrique la liste RÉDUITE des préfixes MAC livrée avec la passerelle
# =============================================================================
# La recherche sur le réseau reconnaît le fabricant d'un appareil d'après son adresse MAC. La liste complète
# (40 000 préfixes) est téléchargée par la passerelle ; cette liste réduite, limitée aux fabricants de caméras,
# sert quand la passerelle n'a pas Internet. À relancer de temps en temps (de nouveaux préfixes sont attribués) :
#     cd vigie-cameras/passerelle && python exporter_fabricants.py <fichier manuf téléchargé>
# Le fichier « manuf » se télécharge à l'adresse reseau.ADRESSE_LISTE.
import sys

from reseau import LISTE_EMBARQUEE, MARQUES_CAMERAS, MARQUES_MIXTES, lire_liste_fabricants


def contenu(texte_manuf: str) -> str:
    """Texte du fichier réduit : une ligne « PREFIXE <tab> fabricant » par préfixe d'un fabricant de caméras."""
    mots = [mot for mot, _ in MARQUES_CAMERAS + MARQUES_MIXTES]
    lignes = [f"{prefixe}\t{nom}" for prefixe, nom in sorted(lire_liste_fabricants(texte_manuf).items()) if any(m in nom.lower() for m in mots)]
    return "# Fichier GÉNÉRÉ par passerelle/exporter_fabricants.py : ne pas modifier à la main.\n" + "\n".join(lignes) + "\n"


if __name__ == "__main__":
    with open(sys.argv[1], encoding="utf-8", errors="replace") as f:
        texte = contenu(f.read())
    with open(LISTE_EMBARQUEE, "w", encoding="utf-8") as f:
        f.write(texte)
    print("Écrit :", LISTE_EMBARQUEE, "—", texte.count("\n") - 1, "préfixes")
