package com.ilkimeren.sarsinti.di

/**
 * Uygulama genelindeki bağımlılıkların tek kaynağı (manuel DI).
 *
 * Kurallar:
 * - Repository'ler burada **arayüz tipiyle** tanımlanır; somut sınıflar [DefaultAppContainer] içinde kurulur.
 * - ViewModel'ler bağımlılıklarını yapıcı (constructor) üzerinden alır, container'ı doğrudan tanımaz.
 *   Bağlantı ViewModel'in `Factory`'sinde kurulur (bkz. `ui/ViewModelFactory.kt`).
 *
 * Eklenecekler (oturum sırasıyla):
 * - 02: `earthquakeRepository`
 * - 06: `settingsRepository`
 * - 08: `kitRepository`
 * - 11: `feltReportRepository`
 * - 12: `circleRepository`
 * - 15: `assemblyAreaRepository`
 */
interface AppContainer

class DefaultAppContainer : AppContainer
