# Règles de réduction du code (R8) pour la version de publication.
# R8 renomme et supprime le code qu'il croit inutilisé. Or le PONT JavaScript (window.VigieAndroid) n'est appelé que par le site,
# depuis JavaScript : R8 ne voit pas ces appels. Sans les règles ci-dessous, il renommerait changerAdresse(), modeDecouverte(), quitterLaPasserelle()…,
# et le site ne les trouverait plus.

# Garder telles quelles toutes les méthodes marquées @JavascriptInterface (leur nom est celui que le site appelle)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
# Garder la classe du pont elle-même et l'annotation
-keep class com.ouoba.vigie.PontVigie { *; }
-keepattributes JavascriptInterface
