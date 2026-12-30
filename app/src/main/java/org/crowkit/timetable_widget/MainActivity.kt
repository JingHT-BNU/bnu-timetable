package org.crowkit.timetable_widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import org.crowkit.timetable_widget.ui.AppEntry
import org.crowkit.timetable_widget.ui.theme.BnuTimetableTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // 系统开屏界面（Android 12+ 使用 SplashScreen，低版本由 core-splashscreen 兼容）
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BnuTimetableTheme {
                AppEntry()
            }
        }
    }
}
