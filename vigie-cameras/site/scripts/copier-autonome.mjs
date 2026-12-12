// Copie le site du MODE AUTONOME (dist-autonome/) dans les ressources de l'application Android.
// Commande : npm run construire-android (construit d'abord le site, puis lance ce programme).
import { cpSync, existsSync, rmSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const ici = path.dirname(fileURLToPath(import.meta.url));
const source = path.join(ici, "..", "dist-autonome");
const assets = path.join(ici, "..", "..", "android", "app", "src", "main", "assets");
const cible = path.join(assets, "autonome");
if (!existsSync(path.join(source, "index.html"))) { console.error("dist-autonome/ est absent : lancez npm run construire-autonome."); process.exit(1); }
rmSync(cible, { recursive: true, force: true });           // on repart d'un dossier propre (aucun ancien fichier)
rmSync(path.join(assets, "demo"), { recursive: true, force: true });   // ancien site de découverte (avant la version 2.0) : plus embarqué
cpSync(source, cible, { recursive: true });
console.log("Site du mode autonome copié dans", path.normalize(cible));
