package app.absentmotion.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.absentmotion.R
import app.absentmotion.ui.theme.Am

/** The bare flower and the name. The glass frame belongs to the launcher icon only. */
@Composable
internal fun HomeTitle() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.cosmos_logo), null, Modifier.size(30.dp))
        Text("Cosmos", Modifier.padding(start = 8.dp), color = Am.HomeInk, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}
