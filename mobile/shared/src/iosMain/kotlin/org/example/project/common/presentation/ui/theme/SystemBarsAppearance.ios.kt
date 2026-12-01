package org.example.project.common.presentation.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import platform.UIKit.UIApplication
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene

@Composable
internal actual fun SystemBarsAppearance(isDark: Boolean, isUserChoice: Boolean) {
    SideEffect {
        // Only a saved choice pins the window. Otherwise the window must keep following
        // the system, because Compose reads isSystemInDarkTheme from it.
        val style = when {
            !isUserChoice -> UIUserInterfaceStyle.UIUserInterfaceStyleUnspecified
            isDark -> UIUserInterfaceStyle.UIUserInterfaceStyleDark
            else -> UIUserInterfaceStyle.UIUserInterfaceStyleLight
        }
        UIApplication.sharedApplication.connectedScenes
            .filterIsInstance<UIWindowScene>()
            .flatMap { it.windows.filterIsInstance<UIWindow>() }
            .forEach { it.overrideUserInterfaceStyle = style }
    }
}
