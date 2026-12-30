package org.crowkit.timetable_widget.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.crowkit.timetable_widget.R

/**
 * 应用入口：先显示开屏加载界面（Logo + 应用名 + 加载指示，约 0.9 秒），
 * 再淡入主界面。系统开屏（Theme.Timetablewidget.Starting）与本界面使用同一张
 * ic_splash_logo 与相近的浅蓝背景，衔接自然。
 */
@Composable
fun AppEntry() {
    var ready by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!ready) {
            delay(900)
            ready = true
        }
    }
    AnimatedContent(
        targetState = ready,
        transitionSpec = {
            fadeIn(tween(380)) togetherWith fadeOut(tween(300))
        },
        label = "app-entry",
    ) { showMain ->
        if (showMain) TimetableApp() else SplashLoadingScreen()
    }
}

@Composable
private fun SplashLoadingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFFF9FBFF), Color(0xFFE3EEFC)))),
    ) {
        // 背景柔和装饰圆
        Box(
            modifier = Modifier
                .size(260.dp)
                .offset(x = 230.dp, y = (-80).dp)
                .clip(CircleShape)
                .background(Color(0xFF147BEA).copy(alpha = 0.07f)),
        )
        Box(
            modifier = Modifier
                .size(230.dp)
                .offset(x = (-90).dp, y = 620.dp)
                .clip(CircleShape)
                .background(Color(0xFF005BAC).copy(alpha = 0.06f)),
        )

        Column(
            modifier = Modifier.align(Alignment.Center).offset(y = (-40).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_splash_logo),
                contentDescription = "BNU课表",
                modifier = Modifier.size(116.dp),
            )
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "BNU课表",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF004A96),
                letterSpacing = 1.5.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "北京师范大学课程表",
                fontSize = 13.sp,
                color = Color(0xFF5B6E88),
                letterSpacing = 1.2.sp,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = Color(0xFF005BAC),
                strokeWidth = 2.4.dp,
                trackColor = Color(0xFF005BAC).copy(alpha = 0.15f),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "正在加载课表…",
                fontSize = 12.sp,
                color = Color(0xFF5B6E88),
                letterSpacing = 0.5.sp,
            )
        }
    }
}
