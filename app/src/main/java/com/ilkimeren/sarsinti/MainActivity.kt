package com.ilkimeren.sarsinti

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ilkimeren.sarsinti.ui.SarsintiApp
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            SarsintiTheme {
                SarsintiApp()
            }
        }
    }
}
