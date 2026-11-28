// Kök derleme dosyası: eklentiler burada tanımlanır, modüllerde uygulanır.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    // KSP (Room derleyicisi için) Oturum 02'de buraya eklenecek.
}
