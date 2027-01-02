package com.mydrop.vpn.ui

import com.mydrop.vpn.core.model.AppDesign
import com.mydrop.vpn.core.model.ThemeMode
import com.mydrop.vpn.ui.theme.PaletteScheme

/** The palette each design paints the app in. */
fun AppDesign.palette(mode: ThemeMode = ThemeMode.Dark): PaletteScheme = when (this) {
    AppDesign.Avaca -> PaletteScheme.Avaca
    // Older installs stored System even though Git was always black.
    AppDesign.Git -> if (mode == ThemeMode.Light) PaletteScheme.GitLight else PaletteScheme.Git
}
