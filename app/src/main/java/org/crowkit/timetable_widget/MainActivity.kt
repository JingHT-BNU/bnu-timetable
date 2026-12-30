package org.crowkit.timetable_widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.crowkit.timetable_widget.ui.TimetableApp
import org.crowkit.timetable_widget.ui.theme.BnuTimetableTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BnuTimetableTheme {
                TimetableApp()
            }
        }
    }
}
