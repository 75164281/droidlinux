package com.ymd.linux

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ymd.linux.ui.DroidRoot

/**
 * 唯一的 Activity：整个界面都是 Compose 写的（纯原生，没有 WebView）。
 * enableEdgeToEdge() 让内容延伸到状态栏和导航栏后面，做出沉浸式观感。
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        setContent {
            DroidRoot()
        }
    }
}