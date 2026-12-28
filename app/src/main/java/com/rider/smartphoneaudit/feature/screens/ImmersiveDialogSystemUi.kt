package com.rider.smartphoneaudit.feature.screens

import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

@Composable
internal fun ImmersiveDialogSystemUi() {
    val dialogView = LocalView.current
    val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
    val controller = remember(dialogWindow) {
        dialogWindow?.let { WindowCompat.getInsetsController(it, it.decorView) }
    }
    val oldSystemBarsVisible = remember(dialogWindow) {
        dialogWindow?.decorView?.let { decor ->
            ViewCompat.getRootWindowInsets(decor)?.isVisible(WindowInsetsCompat.Type.systemBars())
        } ?: true
    }
    val oldBehavior = remember(dialogWindow) {
        controller?.systemBarsBehavior ?: WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
    }
    SideEffect {
        dialogWindow?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
    }
    DisposableEffect(dialogWindow, controller) {
        onDispose {
            controller?.systemBarsBehavior = oldBehavior
            if (oldSystemBarsVisible) controller?.show(WindowInsetsCompat.Type.systemBars())
            else controller?.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}
