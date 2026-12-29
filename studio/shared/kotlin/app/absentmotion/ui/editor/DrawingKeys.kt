package app.absentmotion.ui.editor

import androidx.compose.runtime.getValue
import app.absentmotion.globalState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object DrawingKeys {
    var space by globalState { mutableStateOf(false) }
}
