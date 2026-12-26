# La biométrie et le pont appelé par le site ne doivent pas être renommés par la réduction du code
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
