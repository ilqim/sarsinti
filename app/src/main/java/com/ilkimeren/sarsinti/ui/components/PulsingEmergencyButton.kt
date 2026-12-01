package com.ilkimeren.sarsinti.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ilkimeren.sarsinti.R

/** 18: kalp gibi atan 112 düğmesinin biçimi (köşeleri yumuşatılmış dikdörtgen; kullanıcı isteği). */
val EmergencyButtonShape = RoundedCornerShape(16.dp)

/**
 * 18 (kullanıcı kararı): açık yardım isteği kartlarının solundaki kalp gibi atan 112 düğmesi
 * (Ana Sayfa ve Aile Çemberi). Kartın tersine renkli (kırmızı kartta beyaz); yalnızca çevirici açılır.
 */
@Composable
fun PulsingEmergencyButton(container: Color, content: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.felt_call_112)
    // Dış boşluk (modifier) halkanın dışında kalsın: halka yalnızca düğmenin biçiminde yayılır.
    Box(modifier) {
        Heartbeat(haloColor = container, shape = EmergencyButtonShape) {
            Surface(
                onClick = onClick,
                shape = EmergencyButtonShape,
                color = container,
                contentColor = content,
                modifier = Modifier
                    .size(width = 64.dp, height = 56.dp)
                    .semantics { contentDescription = description },
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(painterResource(R.drawable.ic_call), contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        stringResource(R.string.home_help_call_short),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
