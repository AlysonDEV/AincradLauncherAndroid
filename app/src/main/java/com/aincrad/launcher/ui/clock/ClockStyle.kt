package com.aincrad.launcher.ui.clock

enum class ClockStyle(val title: String, val subtitle: String) {
    MINIMAL_HUD("Minimal HUD", "23:40 ▪ Padrão"),
    CONDENSED_TALL("Condensed Tall", "17 25 • Alto"),
    EDITORIAL_DAY("Editorial Day", "S E G • Barra"),
    STACKED("Stacked", "17 / 30 • 2 linhas"),
    MINIMAL_ANALOG("Minimal Analog", "Mostrador circular"),
    COMPACT("Compacto", "24sp • Discreto"),
    DOT_MATRIX("Dot Matrix", "Estilo LED pontos"),
    HOLLOW_OUTLINE("Hollow Outline", "Contorno vazado"),
    WORD_CLOCK("Word Clock", "Hora por extenso"),
    SPLIT_FLAP("Split-Flap", "Painel retrô"),
    CONCENTRIC_ARC("Concentric Arc", "Anéis Aincrad HUD"),
    BINARY_DOTS("Binary Dots", "Binário 10-bit"),
    HIDDEN("Oculto", "Sem relógio")
}
