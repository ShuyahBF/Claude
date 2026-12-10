# Préparation commune des tests : le dossier de la passerelle est ajouté au chemin de Python, et les données
# de la passerelle vont dans un dossier TEMPORAIRE (les tests n'écrivent jamais dans les vraies données).
import os
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
os.environ["VIGIE_DONNEES"] = tempfile.mkdtemp(prefix="vigie-tests-")
