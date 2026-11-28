# ============================================================================================================
# Installation de GRAPHIFY sur un PC Windows (une seule fois). Fichier de commandes unique, prêt à l'emploi.
#
# MODE D'EMPLOI
#   1. Enregistrer ce fichier sur le bureau sous le nom : installer-graphify-windows.ps1
#   2. Clic droit sur le fichier -> « Exécuter avec PowerShell ».
#      (Si Windows refuse : ouvrir PowerShell, saisir  Set-ExecutionPolicy -Scope CurrentUser RemoteSigned  puis réessayer.)
#   3. Suivre les messages à l'écran. À la fin : « Graphify est installé ».
#   4. Dans Claude Code, ouvrir un dossier de projet et saisir :  /graphify .
#
# CE QUE FAIT CE FICHIER (rien d'autre) : vérifie Python 3.10+, installe pipx, installe le paquet officiel « graphifyy »
# (double y, dépôt Graphify-Labs/graphify), puis enregistre le skill pour Claude Code (dossier .claude\skills\graphify).
# En cas d'erreur : relever le message affiché en rouge et le transmettre. Aucun mot de passe ni clé n'est demandé.
# ATTENTION : ce fichier n'a pas été testé sous Windows (écrit depuis un serveur Linux).
# ============================================================================================================
$ErrorActionPreference = "Stop"
function Fin($texte) { Write-Host ""; Write-Host $texte; Read-Host "Appuyez sur Entrée pour fermer"; }

try {
    Write-Host "== 1/4 Vérification de Python =="
    $python = Get-Command python -ErrorAction SilentlyContinue
    if (-not $python) {
        Fin "Python est introuvable. Installez Python 3.10 ou plus récent depuis https://www.python.org/downloads/ (cochez « Add python.exe to PATH »), puis relancez ce fichier."
        exit 1
    }
    $version = & python -c "import sys; print(sys.version_info.major * 100 + sys.version_info.minor)"
    if ([int]$version -lt 310) { Fin "Python $version détecté : il faut 3.10 ou plus récent. Mettez Python à jour puis relancez ce fichier."; exit 1 }

    Write-Host "== 2/4 Installation de pipx =="
    & python -m pip install --user --quiet pipx
    & python -m pipx ensurepath | Out-Null

    Write-Host "== 3/4 Installation de Graphify (paquet graphifyy) =="
    & python -m pipx install graphifyy --force

    Write-Host "== 4/4 Enregistrement du skill pour Claude Code =="
    $graphify = Join-Path $env:USERPROFILE ".local\bin\graphify.exe"
    if (-not (Test-Path $graphify)) { $graphify = "graphify" }   # au cas où pipx l'aurait placé ailleurs (déjà dans le PATH)
    & $graphify install --platform claude

    Fin "Graphify est installé. Rouvrez Claude Code, puis saisissez  /graphify .  dans un dossier de projet."
}
catch {
    Write-Host "ERREUR : $($_.Exception.Message)" -ForegroundColor Red
    Fin "L'installation s'est arrêtée. Transmettez le message en rouge ci-dessus."
    exit 1
}
