// Copie le site de découverte (dist-demo/) dans les ressources de l'application Android.
// Commande : npm run construire-android (construit d'abord le site, puis lance ce programme).
import { cpSync, existsSync, rmSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const ici = path.dirname(fileURLToPath(import.meta.url));
const source = path.join(ici, "..", "dist-demo");
const cible = path.join(ici, "..", "..", "android", "app", "src", "main", "assets", "demo");
if (!existsSync(path.join(source, "index.html"))) { console.error("dist-demo/ est absent : lancez npm run construire-demo."); process.exit(1); }
rmSync(cible, { recursive: true, force: true });           // on repart d'un dossier propre (aucun ancien fichier)
cpSync(source, cible, { recursive: true });
console.log("Site de découverte copié dans", path.normalize(cible));
