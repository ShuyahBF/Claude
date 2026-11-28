# Graphify (graphe de connaissances pour Claude Code) : outil isolé puis skill enregistré pour Claude Code.
# Un échec ici ne doit JAMAIS empêcher la session de démarrer : le script se termine toujours normalement.
export PATH="$HOME/.local/bin:$PATH"
if command -v uv >/dev/null 2>&1; then uv tool install graphifyy; else pip install --quiet graphifyy; fi \
  && graphify install --platform claude \
  || echo "Graphify : installation non réalisée (sans conséquence pour la session)"
true
