package com.ilkimeren.sarsinti.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.ilkimeren.sarsinti.SarsintiApplication

/**
 * ViewModel fabrikalarında [SarsintiApplication]'a (dolayısıyla AppContainer'a) erişim sağlar.
 *
 * Kullanım:
 * ```
 * class EarthquakesViewModel(private val repository: EarthquakeRepository) : ViewModel() {
 *     companion object {
 *         val Factory = viewModelFactory {
 *             initializer {
 *                 EarthquakesViewModel(sarsintiApplication().container.earthquakeRepository)
 *             }
 *         }
 *     }
 * }
 * ```
 */
fun CreationExtras.sarsintiApplication(): SarsintiApplication =
    checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) {
        "CreationExtras içinde Application bulunamadı."
    } as SarsintiApplication
