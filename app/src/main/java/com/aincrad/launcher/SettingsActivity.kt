package com.aincrad.launcher

import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.aincrad.launcher.data.AppRepository
import com.aincrad.launcher.data.IconPackInfo
import com.aincrad.launcher.data.IconPackManager
import com.aincrad.launcher.data.LauncherThemes
import com.aincrad.launcher.data.PrefsStore
import com.aincrad.launcher.data.WallpaperPresets
import com.aincrad.launcher.media.MediaNotificationListenerService
import com.aincrad.launcher.ui.clock.ClockStyle
import com.aincrad.launcher.ui.clock.MultiStyleClockView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class SettingsActivity : Activity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val navInterpolator = DecelerateInterpolator()

    private lateinit var prefsStore: PrefsStore
    private lateinit var iconPackManager: IconPackManager
    private lateinit var appRepository: AppRepository

    private lateinit var settingsRoot: View
    private lateinit var tvSettingsTitle: TextView
    private lateinit var tvSettingsVersion: TextView

    // Panels
    private lateinit var panelRoot: View
    private lateinit var panelThemes: View
    private lateinit var panelWallpaper: View
    private lateinit var panelTypography: View
    private lateinit var panelIcons: View
    private lateinit var panelWidgets: View
    private lateinit var panelNotifications: View
    private lateinit var panelGestures: View
    private lateinit var panelAnimation: View
    private lateinit var panelUsage: View
    private lateinit var panelHidden: View
    private var currentPanel: View? = null

    // Root subtitles
    private lateinit var tvDefaultStatus: TextView
    private lateinit var tvDefaultSubtitle: TextView
    private lateinit var btnSetDefaultLauncher: View
    private lateinit var tvSubWallpaper: TextView
    private lateinit var tvSubTypography: TextView
    private lateinit var tvSubIcons: TextView
    private lateinit var tvSubWidgets: TextView
    private lateinit var tvSubNotifications: TextView
    private lateinit var tvSubAnimation: TextView
    private lateinit var tvSubUsage: TextView
    private lateinit var tvSubHidden: TextView

    // Sub-panel controls
    private lateinit var tvScrimValue: TextView
    private lateinit var seekScrim: SeekBar

    private lateinit var previewLiveClock: MultiStyleClockView
    private lateinit var tvCurrentTheme: TextView
    private lateinit var tvCurrentFontStyle: TextView
    private lateinit var tvCurrentClockStyle: TextView

    private lateinit var tvCurrentIconStyle: TextView
    private lateinit var tvCurrentIconPack: TextView

    private lateinit var btnWallAincrad: TextView
    private lateinit var btnWallDusk: TextView
    private lateinit var btnWallGlacier: TextView
    private lateinit var btnWallObsidian: TextView
    private lateinit var btnWallMonochromeDunes: TextView
    private lateinit var btnGalleryWallpaper: TextView
    private lateinit var btnSystemWallpaper: TextView

    private lateinit var tvMediaWidgetStatus: TextView
    private lateinit var btnToggleMediaWidget: TextView
    private lateinit var btnMediaNotificationAccess: TextView
    private lateinit var tvMediaPermissionStatus: TextView
    private lateinit var btnSelectStackWidgets: TextView

    private lateinit var btnToggleInlineNotif: TextView
    private lateinit var btnToggleHideStatusBar: TextView

    private lateinit var chipDoubleTapSearch: TextView
    private lateinit var chipDoubleTapAllApps: TextView

    private lateinit var tvDrawerAnimValue: TextView
    private lateinit var seekDrawerAnimMs: SeekBar

    private lateinit var tvUsageBreakerStatus: TextView
    private lateinit var btnToggleUsageBreaker: TextView
    private lateinit var btnUsageBreakerTime: TextView
    private lateinit var btnUsageBreakerApps: TextView

    private lateinit var tvHiddenCount: TextView
    private lateinit var hiddenAppsContainer: LinearLayout

    private var installedPacks: List<IconPackInfo> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_settings)

        prefsStore = PrefsStore(this)
        iconPackManager = IconPackManager(this)
        appRepository = AppRepository(this)

        bindViews()
        currentPanel = panelRoot
        bindQuickThemePreviews()
        setupInsets()
        setupListeners()
        syncUiState()
        loadHiddenApps()
    }

    override fun onResume() {
        super.onResume()
        updateDefaultLauncherStatus()
        updateMediaHudStatus()
        updateRootSubtitles()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (currentPanel !== panelRoot) {
            navigateBackToRoot()
        } else {
            super.onBackPressed()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_ROLE_HOME) {
            updateDefaultLauncherStatus()
        } else if (requestCode == REQ_PICK_WALLPAPER && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            Toast.makeText(this, "Processando papel de parede...", Toast.LENGTH_SHORT).show()
            scope.launch {
                val ok = WallpaperPresets.saveGalleryWallpaper(this@SettingsActivity, uri)
                if (isFinishing || isDestroyed) return@launch
                if (ok) {
                    prefsStore.wallpaperSource = PrefsStore.WallpaperSource.GALLERY
                    prefsStore.bumpWallpaperVersion()
                    updateWallpaperChips()
                    updateRootSubtitles()
                    Toast.makeText(this@SettingsActivity, "Papel de parede da galeria aplicado!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@SettingsActivity, "Falha ao carregar imagem.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun bindViews() {
        settingsRoot = findViewById(R.id.settingsRoot)
        tvSettingsTitle = findViewById(R.id.tvSettingsTitle)
        tvSettingsVersion = findViewById(R.id.tvSettingsVersion)

        panelRoot = findViewById(R.id.panelRoot)
        panelThemes = findViewById(R.id.panelThemes)
        panelWallpaper = findViewById(R.id.panelWallpaper)
        panelTypography = findViewById(R.id.panelTypography)
        panelIcons = findViewById(R.id.panelIcons)
        panelWidgets = findViewById(R.id.panelWidgets)
        panelNotifications = findViewById(R.id.panelNotifications)
        panelGestures = findViewById(R.id.panelGestures)
        panelAnimation = findViewById(R.id.panelAnimation)
        panelUsage = findViewById(R.id.panelUsage)
        panelHidden = findViewById(R.id.panelHidden)

        tvDefaultStatus = findViewById(R.id.tvDefaultStatus)
        tvDefaultSubtitle = findViewById(R.id.tvDefaultSubtitle)
        btnSetDefaultLauncher = findViewById(R.id.btnSetDefaultLauncher)

        tvSubWallpaper = findViewById(R.id.tvSubWallpaper)
        tvSubTypography = findViewById(R.id.tvSubTypography)
        tvSubIcons = findViewById(R.id.tvSubIcons)
        tvSubWidgets = findViewById(R.id.tvSubWidgets)
        tvSubNotifications = findViewById(R.id.tvSubNotifications)
        tvSubAnimation = findViewById(R.id.tvSubAnimation)
        tvSubUsage = findViewById(R.id.tvSubUsage)
        tvSubHidden = findViewById(R.id.tvSubHidden)

        tvScrimValue = findViewById(R.id.tvScrimValue)
        seekScrim = findViewById(R.id.seekScrim)

        previewLiveClock = findViewById(R.id.previewLiveClock)
        tvCurrentTheme = findViewById(R.id.tvCurrentTheme)
        tvCurrentFontStyle = findViewById(R.id.tvCurrentFontStyle)
        tvCurrentClockStyle = findViewById(R.id.tvCurrentClockStyle)

        btnWallAincrad = findViewById(R.id.btnWallAincrad)
        btnWallDusk = findViewById(R.id.btnWallDusk)
        btnWallGlacier = findViewById(R.id.btnWallGlacier)
        btnWallObsidian = findViewById(R.id.btnWallObsidian)
        btnWallMonochromeDunes = findViewById(R.id.btnWallMonochromeDunes)
        btnGalleryWallpaper = findViewById(R.id.btnGalleryWallpaper)
        btnSystemWallpaper = findViewById(R.id.btnSystemWallpaper)

        tvCurrentIconStyle = findViewById(R.id.tvCurrentIconStyle)
        tvCurrentIconPack = findViewById(R.id.tvCurrentIconPack)

        tvMediaWidgetStatus = findViewById(R.id.tvMediaWidgetStatus)
        btnToggleMediaWidget = findViewById(R.id.btnToggleMediaWidget)
        btnMediaNotificationAccess = findViewById(R.id.btnMediaNotificationAccess)
        tvMediaPermissionStatus = findViewById(R.id.tvMediaPermissionStatus)
        btnSelectStackWidgets = findViewById(R.id.btnSelectStackWidgets)

        btnToggleInlineNotif = findViewById(R.id.btnToggleInlineNotif)
        btnToggleHideStatusBar = findViewById(R.id.btnToggleHideStatusBar)

        chipDoubleTapSearch = findViewById(R.id.chipDoubleTapSearch)
        chipDoubleTapAllApps = findViewById(R.id.chipDoubleTapAllApps)

        tvDrawerAnimValue = findViewById(R.id.tvDrawerAnimValue)
        seekDrawerAnimMs = findViewById(R.id.seekDrawerAnimMs)

        tvUsageBreakerStatus = findViewById(R.id.tvUsageBreakerStatus)
        btnToggleUsageBreaker = findViewById(R.id.btnToggleUsageBreaker)
        btnUsageBreakerTime = findViewById(R.id.btnUsageBreakerTime)
        btnUsageBreakerApps = findViewById(R.id.btnUsageBreakerApps)

        tvHiddenCount = findViewById(R.id.tvHiddenCount)
        hiddenAppsContainer = findViewById(R.id.hiddenAppsContainer)
    }

    private fun setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(settingsRoot) { v, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom)
            insets
        }
    }

    private fun setupListeners() {
        findViewById<View>(R.id.btnBackSettings).setOnClickListener {
            if (currentPanel !== panelRoot) {
                navigateBackToRoot()
            } else {
                finish()
            }
        }

        tvSettingsVersion.setOnClickListener {
            startActivity(Intent(this, WhatsNewActivity::class.java))
        }

        btnSetDefaultLauncher.setOnClickListener { requestDefaultLauncher() }

        // Root navigation rows
        findViewById<View>(R.id.rowThemes).setOnClickListener { openSubPanel(panelThemes, "Temas Prontos") }
        findViewById<View>(R.id.rowWallpaper).setOnClickListener { openSubPanel(panelWallpaper, "Papel de Parede") }
        findViewById<View>(R.id.rowTypography).setOnClickListener { openSubPanel(panelTypography, "Cores, Fonte & Relógio") }
        findViewById<View>(R.id.rowIcons).setOnClickListener { openSubPanel(panelIcons, "Ícones") }
        findViewById<View>(R.id.rowWidgets).setOnClickListener { openSubPanel(panelWidgets, "Widget Stack") }
        findViewById<View>(R.id.rowNotifications).setOnClickListener { openSubPanel(panelNotifications, "Notificações & Barra") }
        findViewById<View>(R.id.rowGestures).setOnClickListener { openSubPanel(panelGestures, "Gestos & Bloqueio") }
        findViewById<View>(R.id.rowAnimation).setOnClickListener { openSubPanel(panelAnimation, "Velocidade da Animação") }
        findViewById<View>(R.id.rowUsage).setOnClickListener { openSubPanel(panelUsage, "Usage Breaker") }
        findViewById<View>(R.id.rowHidden).setOnClickListener { openSubPanel(panelHidden, "Apps Ocultos") }

        // 1-Tap Quick Themes
        findViewById<View>(R.id.btnQuickThemeDunes).setOnClickListener {
            applyQuickTheme(
                WallpaperPresets.Preset.MONOCHROME_DUNES,
                PrefsStore.ThemeMode.MONOCHROME_DUNES,
                PrefsStore.FontStyle.SANS_LIGHT,
                PrefsStore.IconStyle.MONOCHROME_HUD,
                45
            )
        }
        findViewById<View>(R.id.btnQuickThemeAincrad).setOnClickListener {
            applyQuickTheme(
                WallpaperPresets.Preset.AINCRAD_GRID,
                PrefsStore.ThemeMode.AINCRAD_SLATE,
                PrefsStore.FontStyle.SANS_SERIF,
                PrefsStore.IconStyle.UNIFORM_SQUIRCLE,
                55
            )
        }
        findViewById<View>(R.id.btnQuickThemeNiagara).setOnClickListener {
            applyQuickTheme(
                WallpaperPresets.Preset.GLACIER_CYAN,
                PrefsStore.ThemeMode.NIAGARA_MIDNIGHT,
                PrefsStore.FontStyle.SANS_SERIF,
                PrefsStore.IconStyle.UNIFORM_CIRCLE,
                55
            )
        }
        findViewById<View>(R.id.btnQuickThemeSakura).setOnClickListener {
            applyQuickTheme(
                WallpaperPresets.Preset.FLOOR_75_DUSK,
                PrefsStore.ThemeMode.SAKURA_DUSK,
                PrefsStore.FontStyle.SERIF,
                PrefsStore.IconStyle.MINIMAL_DOTS,
                55
            )
        }

        // Wallpaper
        btnWallAincrad.setOnClickListener { applyPresetWallpaper(WallpaperPresets.Preset.AINCRAD_GRID) }
        btnWallDusk.setOnClickListener { applyPresetWallpaper(WallpaperPresets.Preset.FLOOR_75_DUSK) }
        btnWallGlacier.setOnClickListener { applyPresetWallpaper(WallpaperPresets.Preset.GLACIER_CYAN) }
        btnWallObsidian.setOnClickListener { applyPresetWallpaper(WallpaperPresets.Preset.OBSIDIAN_MONO) }
        btnWallMonochromeDunes.setOnClickListener { applyPresetWallpaper(WallpaperPresets.Preset.MONOCHROME_DUNES) }

        btnGalleryWallpaper.setOnClickListener {
            try {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                }
                @Suppress("DEPRECATION")
                startActivityForResult(intent, REQ_PICK_WALLPAPER)
            } catch (_: Throwable) {
                Toast.makeText(this, "Não foi possível abrir o seletor de imagens.", Toast.LENGTH_SHORT).show()
            }
        }

        btnSystemWallpaper.setOnClickListener {
            prefsStore.wallpaperSource = PrefsStore.WallpaperSource.SYSTEM
            prefsStore.bumpWallpaperVersion()
            updateWallpaperChips()
            updateRootSubtitles()
            Toast.makeText(this, "Usando papel de parede do sistema.", Toast.LENGTH_SHORT).show()
        }

        seekScrim.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                tvScrimValue.text = "$progress%"
                if (fromUser) {
                    prefsStore.scrimOpacity = progress
                    updateRootSubtitles()
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // Typography & Clock
        findViewById<View>(R.id.btnSelectTheme).setOnClickListener { showThemeDialog() }
        findViewById<View>(R.id.btnSelectFontStyle).setOnClickListener { showFontStyleDialog() }
        findViewById<View>(R.id.btnSelectClockStyle).setOnClickListener { showClockStyleDialog() }

        // Icons
        findViewById<View>(R.id.btnSelectIconStyle).setOnClickListener { showIconStyleDialog() }
        findViewById<View>(R.id.btnSelectIconPack).setOnClickListener { showIconPackDialog() }

        // Widgets & Media
        btnToggleMediaWidget.setOnClickListener {
            val next = !prefsStore.mediaWidgetEnabled
            prefsStore.mediaWidgetEnabled = next
            if (next) prefsStore.mediaPermissionDismissed = false
            updateMediaHudStatus()
            updateRootSubtitles()
        }

        btnMediaNotificationAccess.setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (_: Throwable) {
                Toast.makeText(this, "Abra Configurações > Acesso às notificações.", Toast.LENGTH_SHORT).show()
            }
        }

        btnSelectStackWidgets.setOnClickListener { showStackWidgetsDialog() }

        // Notifications & Status Bar
        btnToggleInlineNotif.setOnClickListener {
            prefsStore.inlineNotificationsEnabled = !prefsStore.inlineNotificationsEnabled
            updateInlineNotifToggle()
            updateRootSubtitles()
        }

        btnToggleHideStatusBar.setOnClickListener {
            prefsStore.hideStatusBarInFavorites = !prefsStore.hideStatusBarInFavorites
            updateHideStatusBarToggle()
            updateRootSubtitles()
        }

        // Gestures & Animation
        chipDoubleTapSearch.setOnClickListener {
            prefsStore.doubleTapAction = PrefsStore.DoubleTapAction.SEARCH
            updateDoubleTapChips()
        }
        chipDoubleTapAllApps.setOnClickListener {
            prefsStore.doubleTapAction = PrefsStore.DoubleTapAction.ALL_APPS
            updateDoubleTapChips()
        }

        seekDrawerAnimMs.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                tvDrawerAnimValue.text = if (progress <= 0) "Desativada" else "$progress ms"
                if (fromUser) {
                    prefsStore.drawerReleaseAnimMs = progress
                    updateRootSubtitles()
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // Usage Breaker
        btnToggleUsageBreaker.setOnClickListener {
            prefsStore.usageBreakerEnabled = !prefsStore.usageBreakerEnabled
            updateUsageBreakerStatus()
            updateRootSubtitles()
        }

        btnUsageBreakerTime.setOnClickListener {
            val options = intArrayOf(15, 20, 30, 45)
            val labels = options.map { "$it minutos" }.toTypedArray()
            val idx = options.indexOf(prefsStore.usageBreakerMinutes).coerceAtLeast(0)
            AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Limite de Uso Contínuo")
                .setSingleChoiceItems(labels, idx) { dialog, which ->
                    prefsStore.usageBreakerMinutes = options[which]
                    updateUsageBreakerStatus()
                    updateRootSubtitles()
                    dialog.dismiss()
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }

        btnUsageBreakerApps.setOnClickListener { showUsageBreakerAppsDialog() }
    }

    private fun openSubPanel(target: View, title: String) {
        val outgoing = currentPanel ?: panelRoot
        if (outgoing === target) return
        currentPanel = target
        tvSettingsTitle.text = title
        val dp = resources.displayMetrics.density

        outgoing.animate().cancel()
        outgoing.visibility = View.GONE

        target.animate().cancel()
        target.visibility = View.VISIBLE
        target.alpha = 0f
        target.translationX = 28f * dp
        target.animate()
            .alpha(1f)
            .translationX(0f)
            .setDuration(180L)
            .setInterpolator(navInterpolator)
            .start()
    }

    private fun navigateBackToRoot() {
        val outgoing = currentPanel ?: return
        if (outgoing === panelRoot) return
        currentPanel = panelRoot
        tvSettingsTitle.text = "Configurações"
        updateRootSubtitles()
        val dp = resources.displayMetrics.density

        outgoing.animate().cancel()
        outgoing.visibility = View.GONE

        panelRoot.animate().cancel()
        panelRoot.visibility = View.VISIBLE
        panelRoot.alpha = 0f
        panelRoot.translationX = -24f * dp
        panelRoot.animate()
            .alpha(1f)
            .translationX(0f)
            .setDuration(180L)
            .setInterpolator(navInterpolator)
            .start()
    }

    private fun syncUiState() {
        updateDefaultLauncherStatus()

        val opacity = prefsStore.scrimOpacity
        seekScrim.progress = opacity
        tvScrimValue.text = "$opacity%"

        updateWallpaperChips()
        applySettingsTheme()
        updateClockStyleLabel()
        updateDoubleTapChips()
        updateHideStatusBarToggle()
        updateInlineNotifToggle()
        val animMs = prefsStore.drawerReleaseAnimMs
        seekDrawerAnimMs.progress = animMs
        tvDrawerAnimValue.text = if (animMs <= 0) "Desativada" else "$animMs ms"
        updateIconStyleLabel()
        updateMediaHudStatus()
        updateUsageBreakerStatus()
        updateRootSubtitles()

        updateIconPackLabel()
        scope.launch {
            val packs = iconPackManager.getInstalledIconPacks()
            if (isFinishing || isDestroyed) return@launch
            installedPacks = packs
            updateIconPackLabel()
        }
    }

    private fun updateRootSubtitles() {
        val wallName = when (prefsStore.wallpaperSource) {
            PrefsStore.WallpaperSource.PRESET -> WallpaperPresets.Preset.fromName(prefsStore.wallpaperPreset).title
            PrefsStore.WallpaperSource.GALLERY -> "Galeria"
            PrefsStore.WallpaperSource.SYSTEM -> "Sistema"
        }
        tvSubWallpaper.text = "$wallName • Scrim ${prefsStore.scrimOpacity}%"
        tvSubTypography.text = "${prefsStore.themeMode.title} • ${prefsStore.clockStyle.title}"
        tvSubIcons.text = prefsStore.iconStyle.label
        val stackCount = prefsStore.getEnabledStackWidgets().size
        val mediaLabel = if (prefsStore.mediaWidgetEnabled) "Mídia HUD" else "Mídia oculta"
        tvSubWidgets.text = "$stackCount itens ativos • $mediaLabel"
        val inlineTxt = if (prefsStore.inlineNotificationsEnabled) "Inline ativo" else "Inline desativado"
        val barTxt = if (prefsStore.hideStatusBarInFavorites) "Barra oculta" else "Barra visível"
        tvSubNotifications.text = "$inlineTxt • $barTxt"
        val animMs = prefsStore.drawerReleaseAnimMs
        tvSubAnimation.text = if (animMs <= 0) "Desativada" else "$animMs ms ao soltar letra"
        tvSubUsage.text = if (prefsStore.usageBreakerEnabled) {
            "Ativo • ${prefsStore.usageBreakerMinutes} min"
        } else {
            "Desativado"
        }
        val hiddenCount = prefsStore.getHiddenApps().size
        tvSubHidden.text = "$hiddenCount apps ocultos"
    }

    private fun isDefaultLauncher(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            }
        }
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val res = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return res?.activityInfo?.packageName == packageName
    }

    private fun updateDefaultLauncherStatus() {
        val active = isDefaultLauncher()
        if (active) {
            tvDefaultStatus.text = "ATIVO"
            tvDefaultStatus.setTextColor(getColor(R.color.status_active))
            tvDefaultSubtitle.text = "Alterar nas configurações do sistema"
        } else {
            tvDefaultStatus.text = "PENDENTE"
            tvDefaultStatus.setTextColor(getColor(R.color.status_pending))
            tvDefaultSubtitle.text = "Toque para definir como tela inicial"
        }
    }

    private fun requestDefaultLauncher() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null &&
                roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            ) {
                try {
                    @Suppress("DEPRECATION")
                    startActivityForResult(
                        roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME),
                        REQ_ROLE_HOME
                    )
                    return
                } catch (_: Throwable) {
                }
            }
        }
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (_: Throwable) {
            Toast.makeText(this, "Abra Configurações > Apps padrão no sistema.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun applyQuickTheme(
        preset: WallpaperPresets.Preset,
        theme: PrefsStore.ThemeMode,
        font: PrefsStore.FontStyle,
        iconStyle: PrefsStore.IconStyle,
        scrim: Int
    ) {
        prefsStore.wallpaperSource = PrefsStore.WallpaperSource.PRESET
        prefsStore.wallpaperPreset = preset.name
        prefsStore.bumpWallpaperVersion()
        prefsStore.themeMode = theme
        prefsStore.fontStyle = font
        prefsStore.iconStyle = iconStyle
        prefsStore.scrimOpacity = scrim

        seekScrim.progress = scrim
        tvScrimValue.text = "$scrim%"
        updateWallpaperChips()
        applySettingsTheme()
        updateIconStyleLabel()
        updateRootSubtitles()
        Toast.makeText(this, "Tema ${theme.title} aplicado!", Toast.LENGTH_SHORT).show()
    }

    private fun applyPresetWallpaper(preset: WallpaperPresets.Preset) {
        prefsStore.wallpaperSource = PrefsStore.WallpaperSource.PRESET
        prefsStore.wallpaperPreset = preset.name
        prefsStore.bumpWallpaperVersion()
        updateWallpaperChips()
        updateRootSubtitles()
        Toast.makeText(this, "Papel de parede ${preset.title} aplicado!", Toast.LENGTH_SHORT).show()
    }

    private fun updateWallpaperChips() {
        val src = prefsStore.wallpaperSource
        val presetName = prefsStore.wallpaperPreset
        applyPresetPreviewButton(btnWallAincrad, WallpaperPresets.Preset.AINCRAD_GRID, src == PrefsStore.WallpaperSource.PRESET && presetName == WallpaperPresets.Preset.AINCRAD_GRID.name)
        applyPresetPreviewButton(btnWallDusk, WallpaperPresets.Preset.FLOOR_75_DUSK, src == PrefsStore.WallpaperSource.PRESET && presetName == WallpaperPresets.Preset.FLOOR_75_DUSK.name)
        applyPresetPreviewButton(btnWallGlacier, WallpaperPresets.Preset.GLACIER_CYAN, src == PrefsStore.WallpaperSource.PRESET && presetName == WallpaperPresets.Preset.GLACIER_CYAN.name)
        applyPresetPreviewButton(btnWallObsidian, WallpaperPresets.Preset.OBSIDIAN_MONO, src == PrefsStore.WallpaperSource.PRESET && presetName == WallpaperPresets.Preset.OBSIDIAN_MONO.name)
        applyPresetPreviewButton(btnWallMonochromeDunes, WallpaperPresets.Preset.MONOCHROME_DUNES, src == PrefsStore.WallpaperSource.PRESET && presetName == WallpaperPresets.Preset.MONOCHROME_DUNES.name)
        applyChipState(btnGalleryWallpaper, src == PrefsStore.WallpaperSource.GALLERY)
        applyChipState(btnSystemWallpaper, src == PrefsStore.WallpaperSource.SYSTEM)
    }

    private fun applyPresetPreviewButton(view: TextView, preset: WallpaperPresets.Preset, selected: Boolean) {
        val dp = resources.displayMetrics.density
        val radius = 10f * dp
        view.clipToOutline = true
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setRoundRect(0, 0, v.width, v.height, radius)
            }
        }
        val scrim = GradientDrawable().apply {
            setColor(Color.argb(110, 12, 16, 22))
        }
        val stroke = GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            cornerRadius = radius
            setStroke(
                (if (selected) 2f * dp else 1f * dp).toInt(),
                if (selected) getColor(R.color.accent_primary) else Color.argb(60, 236, 239, 244)
            )
        }
        view.background = LayerDrawable(arrayOf(WallpaperPresets.createPresetDrawable(preset), scrim, stroke))
        view.setTextColor(if (selected) getColor(R.color.accent_primary) else Color.WHITE)
        view.setShadowLayer(4f, 0f, 1f, Color.argb(180, 0, 0, 0))
    }

    private fun bindQuickThemePreviews() {
        setupQuickThemePreview(R.id.previewQuickDunes, WallpaperPresets.Preset.MONOCHROME_DUNES, PrefsStore.ThemeMode.MONOCHROME_DUNES, PrefsStore.FontStyle.SANS_LIGHT)
        setupQuickThemePreview(R.id.previewQuickAincrad, WallpaperPresets.Preset.AINCRAD_GRID, PrefsStore.ThemeMode.AINCRAD_SLATE, PrefsStore.FontStyle.SANS_SERIF)
        setupQuickThemePreview(R.id.previewQuickNiagara, WallpaperPresets.Preset.GLACIER_CYAN, PrefsStore.ThemeMode.NIAGARA_MIDNIGHT, PrefsStore.FontStyle.SANS_SERIF)
        setupQuickThemePreview(R.id.previewQuickSakura, WallpaperPresets.Preset.FLOOR_75_DUSK, PrefsStore.ThemeMode.SAKURA_DUSK, PrefsStore.FontStyle.SERIF)
    }

    private fun setupQuickThemePreview(
        containerId: Int,
        preset: WallpaperPresets.Preset,
        theme: PrefsStore.ThemeMode,
        font: PrefsStore.FontStyle
    ) {
        val container = findViewById<FrameLayout>(containerId) ?: return
        val spec = LauncherThemes.resolve(this, theme)
        val dp = resources.displayMetrics.density
        val radius = 8f * dp
        container.clipToOutline = true
        container.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setRoundRect(0, 0, v.width, v.height, radius)
            }
        }
        val border = GradientDrawable().apply {
            setColor(Color.argb(55, 10, 12, 16))
            cornerRadius = radius
            setStroke((1f * dp).toInt(), Color.argb(70, 236, 239, 244))
        }
        container.background = LayerDrawable(arrayOf(WallpaperPresets.createPresetDrawable(preset), border))
        container.removeAllViews()

        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        val timeTv = TextView(this).apply {
            text = "23:40"
            textSize = 9f
            typeface = Typeface.create(font.toTypeface(), Typeface.BOLD)
            setTextColor(spec.textPrimary)
            gravity = Gravity.CENTER
        }
        val dotsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (4 * dp).toInt() }
        }
        val dotColors = intArrayOf(spec.textPrimary, spec.accent, spec.textSecondary)
        for (i in dotColors.indices) {
            val dot = View(this).apply {
                val sz = (4 * dp).toInt()
                val lp = LinearLayout.LayoutParams(sz, sz)
                if (i > 0) lp.marginStart = (3 * dp).toInt()
                layoutParams = lp
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(dotColors[i])
                }
            }
            dotsRow.addView(dot)
        }
        inner.addView(timeTv)
        inner.addView(dotsRow)
        container.addView(inner)
    }

    private fun updateMediaHudStatus() {
        val enabled = prefsStore.mediaWidgetEnabled
        val hasPermission = MediaNotificationListenerService.isEnabled(this)

        if (enabled) {
            tvMediaWidgetStatus.text = "ATIVADO"
            tvMediaWidgetStatus.setTextColor(getColor(R.color.status_active))
            btnToggleMediaWidget.text = "Desativar"
            applyChipState(btnToggleMediaWidget, true)
        } else {
            tvMediaWidgetStatus.text = "DESATIVADO"
            tvMediaWidgetStatus.setTextColor(getColor(R.color.on_surface_secondary))
            btnToggleMediaWidget.text = "Ativar"
            applyChipState(btnToggleMediaWidget, false)
        }

        if (hasPermission) {
            tvMediaPermissionStatus.text = "Permissão de notificações: ATIVA"
            tvMediaPermissionStatus.setTextColor(getColor(R.color.status_active))
        } else {
            tvMediaPermissionStatus.text = "Permissão de notificações: PENDENTE"
            tvMediaPermissionStatus.setTextColor(getColor(R.color.status_pending))
        }

        val activeCount = prefsStore.getEnabledStackWidgets().size
        btnSelectStackWidgets.text = "Itens do Widget Stack ($activeCount ativos)"
    }

    private fun showStackWidgetsDialog() {
        val types = PrefsStore.StackWidgetType.entries
        val current = prefsStore.getEnabledStackWidgets().toMutableSet()
        val labels = types.map { it.title }.toTypedArray()
        val checked = BooleanArray(types.size) { current.contains(types[it]) }

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Itens do Widget Stack")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                val item = types[which]
                if (isChecked) current.add(item) else current.remove(item)
            }
            .setPositiveButton("Salvar") { _, _ ->
                val ordered = types.filter { current.contains(it) }
                prefsStore.setEnabledStackWidgets(ordered)
                updateMediaHudStatus()
                updateRootSubtitles()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun applySettingsTheme() {
        val mode = prefsStore.themeMode
        val spec = LauncherThemes.resolve(this, mode)
        val font = prefsStore.fontStyle
        val tf = font.toTypeface()
        tvCurrentTheme.text = mode.title
        tvCurrentFontStyle.text = font.label
        tvSettingsTitle.typeface = Typeface.create(tf, Typeface.BOLD)
        tvSettingsVersion.typeface = Typeface.create(tf, Typeface.BOLD)
        tvSettingsVersion.setTextColor(spec.accent)
        if (!spec.isLight) {
            settingsRoot.setBackgroundColor(spec.bgPrimary)
        } else {
            settingsRoot.setBackgroundColor(getColor(R.color.surface_primary))
        }

        val clockStyle = prefsStore.clockStyle
        if (clockStyle == ClockStyle.HIDDEN) {
            previewLiveClock.visibility = View.GONE
        } else {
            previewLiveClock.visibility = View.VISIBLE
            previewLiveClock.setColors(spec.textPrimary, spec.textSecondary, spec.accent)
            previewLiveClock.setClockTypeface(tf)
            previewLiveClock.setStyle(clockStyle)
            previewLiveClock.refreshTime()
        }
    }

    private fun showFontStyleDialog() {
        val fonts = PrefsStore.FontStyle.entries
        val currentFont = prefsStore.fontStyle
        val spec = LauncherThemes.resolve(this, prefsStore.themeMode)
        val dp = resources.displayMetrics.density
        val pad = (12 * dp).toInt()
        val listView = ListView(this).apply {
            dividerHeight = 0
            setPadding(pad, pad / 2, pad, pad / 2)
        }
        val dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Fonte / Letra")
            .setView(listView)
            .setNegativeButton("Cancelar", null)
            .create()

        listView.adapter = object : BaseAdapter() {
            override fun getCount(): Int = fonts.size
            override fun getItem(position: Int): PrefsStore.FontStyle = fonts[position]
            override fun getItemId(position: Int): Long = position.toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row = (convertView as? LinearLayout) ?: LinearLayout(this@SettingsActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(pad, (12 * dp).toInt(), pad, (12 * dp).toInt())
                }
                row.removeAllViews()
                val font = fonts[position]
                val tf = font.toTypeface()
                val selected = font == currentFont
                row.setBackgroundResource(if (selected) R.drawable.bg_chip_selected else R.drawable.bg_chip_unselected)

                val nameTv = TextView(this@SettingsActivity).apply {
                    text = font.label
                    textSize = 14f
                    typeface = tf
                    setTextColor(if (selected) getColor(R.color.accent_primary) else getColor(R.color.on_surface_primary))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                val sampleTv = TextView(this@SettingsActivity).apply {
                    text = "Aincrad 23:40"
                    textSize = 13f
                    typeface = tf
                    setTextColor(spec.accent)
                }

                row.addView(nameTv)
                row.addView(sampleTv)
                row.setOnClickListener {
                    prefsStore.fontStyle = font
                    applySettingsTheme()
                    updateRootSubtitles()
                    dialog.dismiss()
                }
                return row
            }
        }
        dialog.show()
    }

    private fun showThemeDialog() {
        val modes = PrefsStore.ThemeMode.entries
        val currentMode = prefsStore.themeMode
        val dp = resources.displayMetrics.density
        val pad = (12 * dp).toInt()
        val listView = ListView(this).apply {
            dividerHeight = 0
            setPadding(pad, pad / 2, pad, pad / 2)
        }
        val dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Tema (Cores & Fontes)")
            .setView(listView)
            .setNegativeButton("Cancelar", null)
            .create()

        listView.adapter = object : BaseAdapter() {
            override fun getCount(): Int = modes.size
            override fun getItem(position: Int): PrefsStore.ThemeMode = modes[position]
            override fun getItemId(position: Int): Long = position.toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row = (convertView as? LinearLayout) ?: LinearLayout(this@SettingsActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(pad, (10 * dp).toInt(), pad, (10 * dp).toInt())
                }
                row.removeAllViews()
                val mode = modes[position]
                val spec = LauncherThemes.resolve(this@SettingsActivity, mode)
                val selected = mode == currentMode

                row.setBackgroundResource(if (selected) R.drawable.bg_chip_selected else R.drawable.bg_chip_unselected)

                val dotBg = View(this@SettingsActivity).apply {
                    val sz = (20 * dp).toInt()
                    layoutParams = LinearLayout.LayoutParams(sz, sz)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(spec.bgPrimary)
                        setStroke((1f * dp).toInt(), Color.argb(90, 236, 239, 244))
                    }
                }
                val dotAccent = View(this@SettingsActivity).apply {
                    val sz = (20 * dp).toInt()
                    val lp = LinearLayout.LayoutParams(sz, sz)
                    lp.marginStart = (-6 * dp).toInt()
                    layoutParams = lp
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(spec.accent)
                    }
                }
                val labelTv = TextView(this@SettingsActivity).apply {
                    text = mode.title
                    textSize = 14f
                    typeface = spec.typeface
                    setTextColor(if (selected) getColor(R.color.accent_primary) else getColor(R.color.on_surface_primary))
                    val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    lp.marginStart = (12 * dp).toInt()
                    layoutParams = lp
                }

                row.addView(dotBg)
                row.addView(dotAccent)
                row.addView(labelTv)
                row.setOnClickListener {
                    if (mode == PrefsStore.ThemeMode.MATERIAL_YOU && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                        Toast.makeText(this@SettingsActivity, "Material You requer Android 12+; usando fallback ciano.", Toast.LENGTH_SHORT).show()
                    }
                    prefsStore.themeMode = mode
                    applySettingsTheme()
                    updateRootSubtitles()
                    dialog.dismiss()
                }
                return row
            }
        }
        dialog.show()
    }

    private fun updateClockStyleLabel() {
        tvCurrentClockStyle.text = prefsStore.clockStyle.title
    }

    private fun showClockStyleDialog() {
        val styles = ClockStyle.entries
        val currentStyle = prefsStore.clockStyle
        val spec = LauncherThemes.resolve(this, prefsStore.themeMode)
        val tf = prefsStore.fontStyle.toTypeface()
        val dp = resources.displayMetrics.density
        val pad = (10 * dp).toInt()

        val rv = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@SettingsActivity)
            setHasFixedSize(true)
            setPadding(pad, pad / 2, pad, pad / 2)
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Estilo do Relógio")
            .setView(rv)
            .setNegativeButton("Cancelar", null)
            .create()

        rv.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun getItemCount(): Int = styles.size

            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val row = LinearLayout(this@SettingsActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = RecyclerView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        (76 * dp).toInt()
                    ).apply { bottomMargin = (6 * dp).toInt() }
                    setPadding((10 * dp).toInt(), (6 * dp).toInt(), (10 * dp).toInt(), (6 * dp).toInt())
                }

                val previewFrame = FrameLayout(this@SettingsActivity).apply {
                    layoutParams = LinearLayout.LayoutParams((108 * dp).toInt(), (56 * dp).toInt())
                }
                val miniClock = MultiStyleClockView(this@SettingsActivity).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        (166 * dp).toInt(),
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER_VERTICAL
                    )
                    scaleX = 0.62f
                    scaleY = 0.62f
                    pivotX = 0f
                    pivotY = 24f * dp
                }
                previewFrame.addView(miniClock)

                val textCol = LinearLayout(this@SettingsActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = (10 * dp).toInt()
                    }
                }
                val titleTv = TextView(this@SettingsActivity).apply {
                    textSize = 14f
                    typeface = Typeface.create(tf, Typeface.BOLD)
                }
                val subTv = TextView(this@SettingsActivity).apply {
                    textSize = 11f
                    setTextColor(getColor(R.color.on_surface_secondary))
                }
                textCol.addView(titleTv)
                textCol.addView(subTv)

                row.addView(previewFrame)
                row.addView(textCol)

                return object : RecyclerView.ViewHolder(row) {
                    init {
                        row.setTag(R.id.tvCurrentClockStyle, miniClock)
                        row.setTag(R.id.tvSettingsTitle, titleTv)
                        row.setTag(R.id.tvSettingsVersion, subTv)
                    }
                }
            }

            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                val style = styles[position]
                val selected = style == currentStyle
                val row = holder.itemView
                row.setBackgroundResource(if (selected) R.drawable.bg_chip_selected else R.drawable.bg_chip_unselected)

                val miniClock = row.getTag(R.id.tvCurrentClockStyle) as MultiStyleClockView
                val titleTv = row.getTag(R.id.tvSettingsTitle) as TextView
                val subTv = row.getTag(R.id.tvSettingsVersion) as TextView

                titleTv.text = style.title
                titleTv.setTextColor(if (selected) getColor(R.color.accent_primary) else getColor(R.color.on_surface_primary))
                subTv.text = style.subtitle

                if (style == ClockStyle.HIDDEN) {
                    miniClock.visibility = View.INVISIBLE
                } else {
                    miniClock.visibility = View.VISIBLE
                    miniClock.setColors(spec.textPrimary, spec.textSecondary, spec.accent)
                    miniClock.setClockTypeface(tf)
                    miniClock.setStyle(style)
                    miniClock.refreshTime()
                }

                row.setOnClickListener {
                    prefsStore.clockStyle = style
                    updateClockStyleLabel()
                    applySettingsTheme()
                    updateRootSubtitles()
                    dialog.dismiss()
                }
            }
        }
        dialog.show()
    }

    private fun updateUsageBreakerStatus() {
        val enabled = prefsStore.usageBreakerEnabled
        val appsCount = prefsStore.getUsageBreakerApps().size
        btnUsageBreakerTime.text = "Limite: ${prefsStore.usageBreakerMinutes} min"
        btnUsageBreakerApps.text = "Selecionar Apps Monitorados ($appsCount)"

        if (enabled) {
            tvUsageBreakerStatus.text = "ATIVADO"
            tvUsageBreakerStatus.setTextColor(getColor(R.color.status_active))
            btnToggleUsageBreaker.text = "Desativar"
            applyChipState(btnToggleUsageBreaker, true)
        } else {
            tvUsageBreakerStatus.text = "DESATIVADO"
            tvUsageBreakerStatus.setTextColor(getColor(R.color.on_surface_secondary))
            btnToggleUsageBreaker.text = "Ativar"
            applyChipState(btnToggleUsageBreaker, false)
        }
    }

    private fun showUsageBreakerAppsDialog() {
        scope.launch {
            val allApps = appRepository.loadAllApps()
            if (isFinishing || isDestroyed) return@launch
            val selected = prefsStore.getUsageBreakerApps().toMutableSet()
            val labels = allApps.map { it.label }.toTypedArray()
            val checked = BooleanArray(allApps.size) { selected.contains(allApps[it].packageName) }

            AlertDialog.Builder(this@SettingsActivity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Apps Monitorados (Usage Breaker)")
                .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                    val pkg = allApps[which].packageName
                    if (isChecked) selected.add(pkg) else selected.remove(pkg)
                }
                .setPositiveButton("Salvar") { _, _ ->
                    prefsStore.setUsageBreakerApps(selected)
                    updateUsageBreakerStatus()
                    updateRootSubtitles()
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }
    }

    private fun updateDoubleTapChips() {
        val action = prefsStore.doubleTapAction
        applyChipState(chipDoubleTapSearch, action == PrefsStore.DoubleTapAction.SEARCH)
        applyChipState(chipDoubleTapAllApps, action == PrefsStore.DoubleTapAction.ALL_APPS)
    }

    private fun updateHideStatusBarToggle() {
        val hide = prefsStore.hideStatusBarInFavorites
        btnToggleHideStatusBar.text = if (hide) "ATIVADO" else "DESATIVADO"
        applyChipState(btnToggleHideStatusBar, hide)
    }

    private fun updateInlineNotifToggle() {
        val enabled = prefsStore.inlineNotificationsEnabled
        btnToggleInlineNotif.text = if (enabled) "ATIVADO" else "DESATIVADO"
        applyChipState(btnToggleInlineNotif, enabled)
    }

    private fun applyChipState(view: TextView, selected: Boolean) {
        view.setBackgroundResource(if (selected) R.drawable.bg_chip_selected else R.drawable.bg_chip_unselected)
        view.setTextColor(getColor(if (selected) R.color.accent_primary else R.color.on_surface_primary))
    }

    private fun updateIconStyleLabel() {
        tvCurrentIconStyle.text = prefsStore.iconStyle.label
    }

    private fun showIconStyleDialog() {
        val styles = PrefsStore.IconStyle.entries
        val currentStyle = prefsStore.iconStyle
        val spec = LauncherThemes.resolve(this, prefsStore.themeMode)
        val dp = resources.displayMetrics.density
        val pad = (12 * dp).toInt()
        val listView = ListView(this).apply {
            dividerHeight = 0
            setPadding(pad, pad / 2, pad, pad / 2)
        }
        val dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Estilo de Ícones")
            .setView(listView)
            .setNegativeButton("Cancelar", null)
            .create()

        listView.adapter = object : BaseAdapter() {
            override fun getCount(): Int = styles.size
            override fun getItem(position: Int): PrefsStore.IconStyle = styles[position]
            override fun getItemId(position: Int): Long = position.toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row = (convertView as? LinearLayout) ?: LinearLayout(this@SettingsActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(pad, (10 * dp).toInt(), pad, (10 * dp).toInt())
                }
                row.removeAllViews()
                val style = styles[position]
                val selected = style == currentStyle
                row.setBackgroundResource(if (selected) R.drawable.bg_chip_selected else R.drawable.bg_chip_unselected)

                val previewBox = FrameLayout(this@SettingsActivity).apply {
                    val sz = (32 * dp).toInt()
                    layoutParams = LinearLayout.LayoutParams(sz, sz)
                }

                when (style) {
                    PrefsStore.IconStyle.UNIFORM_SQUIRCLE -> {
                        previewBox.background = GradientDrawable().apply {
                            setColor(0xFF1E242E.toInt())
                            cornerRadius = 9f * dp
                            setStroke((1f * dp).toInt(), Color.argb(65, 236, 239, 244))
                        }
                        previewBox.addView(View(this@SettingsActivity).apply {
                            val sz = (14 * dp).toInt()
                            layoutParams = FrameLayout.LayoutParams(sz, sz, Gravity.CENTER)
                            background = GradientDrawable().apply {
                                setColor(spec.accent)
                                cornerRadius = 4f * dp
                            }
                        })
                    }
                    PrefsStore.IconStyle.UNIFORM_CIRCLE -> {
                        previewBox.background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(0xFF1E242E.toInt())
                            setStroke((1f * dp).toInt(), Color.argb(65, 236, 239, 244))
                        }
                        previewBox.addView(View(this@SettingsActivity).apply {
                            val sz = (14 * dp).toInt()
                            layoutParams = FrameLayout.LayoutParams(sz, sz, Gravity.CENTER)
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(spec.accent)
                            }
                        })
                    }
                    PrefsStore.IconStyle.MONOCHROME_HUD -> {
                        previewBox.background = GradientDrawable().apply {
                            setColor(0xFF1E242E.toInt())
                            cornerRadius = 9f * dp
                            setStroke((1f * dp).toInt(), spec.accent)
                        }
                        previewBox.addView(ImageView(this@SettingsActivity).apply {
                            val sz = (18 * dp).toInt()
                            layoutParams = FrameLayout.LayoutParams(sz, sz, Gravity.CENTER)
                            setImageResource(R.drawable.ic_settings)
                            setColorFilter(spec.accent)
                        })
                    }
                    PrefsStore.IconStyle.MINIMAL_DOTS -> {
                        previewBox.addView(View(this@SettingsActivity).apply {
                            val sz = (12 * dp).toInt()
                            layoutParams = FrameLayout.LayoutParams(sz, sz, Gravity.CENTER)
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(spec.accent)
                            }
                        })
                    }
                }

                val labelTv = TextView(this@SettingsActivity).apply {
                    text = style.label
                    textSize = 14f
                    setTextColor(if (selected) getColor(R.color.accent_primary) else getColor(R.color.on_surface_primary))
                    val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    lp.marginStart = (12 * dp).toInt()
                    layoutParams = lp
                }

                row.addView(previewBox)
                row.addView(labelTv)
                row.setOnClickListener {
                    prefsStore.iconStyle = style
                    updateIconStyleLabel()
                    updateRootSubtitles()
                    dialog.dismiss()
                }
                return row
            }
        }
        dialog.show()
    }

    private fun updateIconPackLabel() {
        val currentPkg = prefsStore.iconPackPackage
        if (currentPkg == null) {
            tvCurrentIconPack.text = "Padrão do Sistema"
        } else {
            val match = installedPacks.firstOrNull { it.packageName == currentPkg }
            tvCurrentIconPack.text = match?.label ?: currentPkg
        }
    }

    private fun showIconPackDialog() {
        scope.launch {
            val packs = iconPackManager.getInstalledIconPacks()
            if (isFinishing || isDestroyed) return@launch
            installedPacks = packs

            val labels = ArrayList<String>(installedPacks.size + 1)
            labels.add("Padrão do Sistema")
            for (pack in installedPacks) {
                labels.add(pack.label)
            }

            val currentPkg = prefsStore.iconPackPackage
            val checkedIndex = if (currentPkg == null) {
                0
            } else {
                val idx = installedPacks.indexOfFirst { it.packageName == currentPkg }
                if (idx >= 0) idx + 1 else 0
            }

            AlertDialog.Builder(this@SettingsActivity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Pacote de Ícones")
                .setSingleChoiceItems(labels.toTypedArray(), checkedIndex) { dialog, which ->
                    prefsStore.iconPackPackage = if (which == 0) null else installedPacks[which - 1].packageName
                    updateIconPackLabel()
                    dialog.dismiss()
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }
    }

    private fun loadHiddenApps() {
        scope.launch {
            val hiddenKeys = prefsStore.getHiddenApps()
            val allApps = appRepository.loadAllApps()
            if (isFinishing || isDestroyed) return@launch
            val appByKey = allApps.associateBy { it.key }
            renderHiddenApps(hiddenKeys, appByKey)
        }
    }

    private fun renderHiddenApps(hiddenKeys: Set<String>, appByKey: Map<String, com.aincrad.launcher.model.AppEntry>) {
        hiddenAppsContainer.removeAllViews()
        tvHiddenCount.text = "Apps Ocultos (${hiddenKeys.size})"
        tvSubHidden.text = "${hiddenKeys.size} apps ocultos"

        if (hiddenKeys.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "Nenhum app oculto no momento."
                textSize = 13f
                setTextColor(getColor(R.color.on_surface_secondary))
            }
            hiddenAppsContainer.addView(emptyTv)
            return
        }

        val dp = resources.displayMetrics.density
        for (key in hiddenKeys.sorted()) {
            val entry = appByKey[key]
            val label = entry?.label ?: key.substringBefore('/')

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, (6 * dp).toInt(), 0, (6 * dp).toInt())
            }

            val nameTv = TextView(this).apply {
                text = label
                textSize = 14f
                setTextColor(getColor(R.color.on_surface_primary))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val restoreBtn = TextView(this).apply {
                text = "RESTAURAR"
                textSize = 11f
                setTextColor(getColor(R.color.accent_primary))
                setPadding((10 * dp).toInt(), (6 * dp).toInt(), (10 * dp).toInt(), (6 * dp).toInt())
                setBackgroundResource(R.drawable.bg_chip_selected)
                setOnClickListener {
                    prefsStore.unhideApp(key)
                    loadHiddenApps()
                }
            }

            row.addView(nameTv)
            row.addView(restoreBtn)
            hiddenAppsContainer.addView(row)
        }
    }

    private companion object {
        const val REQ_ROLE_HOME = 1001
        const val REQ_PICK_WALLPAPER = 1002
    }
}
