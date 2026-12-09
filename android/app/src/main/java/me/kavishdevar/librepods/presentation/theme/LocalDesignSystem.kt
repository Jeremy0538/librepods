package me.kavishdevar.librepods.presentation.theme

import android.content.SharedPreferences
import androidx.compose.runtime.compositionLocalOf

enum class DesignSystem {
    Apple,
    Material,
    OneUI
}

val LocalDesignSystem = compositionLocalOf {
    DesignSystem.Apple
}

const val DESIGN_SYSTEM_PREF = "design_system"

// "design_system" supersedes the older "m3e_enabled" boolean, which is still honoured when unset
fun SharedPreferences.designSystem(): DesignSystem =
    getString(DESIGN_SYSTEM_PREF, null)
        ?.let { name -> DesignSystem.entries.firstOrNull { it.name == name } }
        ?: if (getBoolean("m3e_enabled", true)) DesignSystem.Material else DesignSystem.Apple
