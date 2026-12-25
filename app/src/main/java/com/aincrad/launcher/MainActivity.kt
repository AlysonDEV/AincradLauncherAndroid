package com.aincrad.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.LauncherApps
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.UserHandle
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.PathInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.aincrad.launcher.data.AppRepository
import com.aincrad.launcher.data.FavoritesStore
import com.aincrad.launcher.data.IconCache
import com.aincrad.launcher.data.IconPackManager
import com.aincrad.launcher.data.LauncherThemes
import com.aincrad.launcher.data.PrefsStore
import com.aincrad.launcher.data.WallpaperPresets
import com.aincrad.launcher.media.MediaHudController
import com.aincrad.launcher.media.MediaNotificationListenerService
import com.aincrad.launcher.media.NotificationStore
import com.aincrad.launcher.model.AppEntry
import com.aincrad.launcher.service.ScreenLockAccessibilityService
import com.aincrad.launcher.ui.AppAdapter
import com.aincrad.launcher.ui.AppListItem
import com.aincrad.launcher.ui.SwipeStackFrameLayout
import com.aincrad.launcher.ui.WaveAlphabetView
import com.aincrad.launcher.ui.clock.ClockStyle
import com.aincrad.launcher.ui.clock.MultiStyleClockView
import com.aincrad.launcher.util.QuickMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var repository: AppRepository
    private lateinit var favoritesStore: FavoritesStore
    private lateinit var iconCache: IconCache
    private lateinit var prefsStore: PrefsStore
    private lateinit var iconPackManager: IconPackManager

    private lateinit var homeAdapter: AppAdapter
    private lateinit var searchAdapter: AppAdapter

    private lateinit var rootContainer: View
    private lateinit var insetsController: WindowInsetsControllerCompat
    private lateinit var launcherWallpaperView: ImageView
    private lateinit var scrimOverlay: View
    private lateinit var homeContent: View
    private lateinit var headerContainer: View
    private lateinit var multiClockView: MultiStyleClockView
    private lateinit var tvDateLine: TextView
    private lateinit var usageBreakerBanner: View
    private lateinit var tvUsageBreakerText: TextView
    private lateinit var btnDismissUsageBreaker: View
    private lateinit var widgetStackContainer: View
    private lateinit var widgetStackFrame: SwipeStackFrameLayout
    private lateinit var stackPageMedia: View
    private lateinit var stackPageSummary: View
    private lateinit var tvSummaryGreeting: TextView
    private lateinit var tvSummarySub: TextView
    private lateinit var stackPageNotes: View
    private lateinit var tvNoteTitle: TextView
    private lateinit var tvNoteContent: TextView
    private lateinit var stackPageTools: View
    private lateinit var btnToolCamera: TextView
    private lateinit var btnToolAlarm: TextView
    private lateinit var btnToolSettings: TextView
    private lateinit var btnToolEditStack: TextView
    private lateinit var dotWrap0: View
    private lateinit var dotWrap1: View
    private lateinit var dotWrap2: View
    private lateinit var dotWrap3: View
    private lateinit var dotStack0: View
    private lateinit var dotStack1: View
    private lateinit var dotStack2: View
    private lateinit var dotStack3: View
    private lateinit var mediaPermissionPill: View
    private lateinit var tvMediaPermissionPrompt: View
    private lateinit var btnDismissMediaPermission: View
    private lateinit var mediaHudCard: View
    private lateinit var ivMediaArt: ImageView
    private lateinit var tvMediaTitle: TextView
    private lateinit var tvMediaArtist: TextView
    private lateinit var btnMediaPlayPause: ImageButton
    private lateinit var btnMediaNext: ImageButton
    private lateinit var mediaProgressBar: ProgressBar
    private lateinit var dividerLine: View

    private lateinit var mediaHudController: MediaHudController
    private var statusBarShown: Boolean = true

    private lateinit var rvApps: RecyclerView
    private lateinit var homeLayoutManager: LinearLayoutManager
    private lateinit var tvSectionLabel: TextView
    private lateinit var tvBackToFav: TextView
    private lateinit var waveAlphabet: WaveAlphabetView
    private lateinit var leftAlphabetTouchZone: View

    private lateinit var searchOverlay: View
    private lateinit var rvSearchResults: RecyclerView
    private lateinit var etSearch: EditText
    private lateinit var btnClearSearch: View
    private lateinit var tvSearchSectionLabel: TextView
    private lateinit var calcCard: View
    private lateinit var tvCalcExpr: TextView
    private lateinit var tvCalcResult: TextView
    private lateinit var btnWebSearch: View
    private lateinit var tvWebSearchLabel: TextView

    private lateinit var popupOverlay: View
    private lateinit var ivPopupIcon: ImageView
    private lateinit var tvPopupTitle: TextView
    private lateinit var btnPopupFavorite: TextView
    private lateinit var btnPopupFolder: TextView
    private lateinit var popupShortcutsContainer: LinearLayout
    private lateinit var btnPopupAppInfo: TextView
    private lateinit var btnPopupHide: TextView

    private lateinit var folderPopupOverlay: View
    private lateinit var tvFolderPopupTitle: TextView
    private lateinit var folderAppsContainer: LinearLayout

    private var rawAllApps: List<AppEntry> = emptyList()
    private var allApps: List<AppEntry> = emptyList()
    private var fullDrawerItems: List<AppListItem> = emptyList()
    private val letterHeaderIndices = HashMap<Char, Int>(28)
    private val letterScrubGroups = HashMap<Char, List<AppListItem>>(28)
    private var showingAllApps = false
    private var appliedIconPack: String? = null
    private val decelerateInterpolator = DecelerateInterpolator()
    private val emphasizedDecelerate = PathInterpolator(0.05f, 0.7f, 0.1f, 1.0f)

    private val localePtBr = Locale("pt", "BR")
    private val dateFormat = SimpleDateFormat("EEE, dd MMM", localePtBr)
    private var lastAppliedTheme: PrefsStore.ThemeMode? = null
    private var lastAppliedFontStyle: PrefsStore.FontStyle? = null
    private var lastAppliedClockStyle: ClockStyle? = null
    private var lastAppliedScrim: Int = -1
    private var lastAppliedWallpaperVersion: Long = -1L
    private var lastAppliedIconStyle: PrefsStore.IconStyle? = null
    private var initialIsSystemWallpaper: Boolean = false
    private var sysTopInset: Int = 0
    private var sysBottomInset: Int = 0
    private var topBreathingPx: Int = 0
    private var currentSearchQuery: String = ""
    private var currentStackPage: Int = 0
    private var enabledStackWidgets: List<PrefsStore.StackWidgetType> = emptyList()
    private var galleryWallpaperBitmap: Bitmap? = null
    private val scrimDrawable = GradientDrawable().apply {
        orientation = GradientDrawable.Orientation.TOP_BOTTOM
    }
    private val scrimColors = IntArray(2)
    private var popupShortcutsJob: Job? = null
    private var wallpaperLoadJob: Job? = null

    private val timeTickReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            multiClockView.refreshTime()
            updateSummaryCard()
        }
    }

    private val notifListener: () -> Unit = {
        homeAdapter.updateNotifications(
            NotificationStore.getSnapshot(),
            !showingAllApps && prefsStore.inlineNotificationsEnabled
        )
    }

    private val packageCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            iconCache.invalidatePackage(packageName)
            reloadApps()
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) {
            reloadApps()
        }

        override fun onPackageChanged(packageName: String, user: UserHandle) {
            iconCache.invalidatePackage(packageName)
            reloadApps()
        }

        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            reloadApps()
        }

        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            reloadApps()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        WindowCompat.setDecorFitsSystemWindows(window, false)
        prefsStore = PrefsStore(this)
        initialIsSystemWallpaper = prefsStore.wallpaperSource == PrefsStore.WallpaperSource.SYSTEM
        if (initialIsSystemWallpaper) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            val initSpec = LauncherThemes.resolve(this, prefsStore.themeMode)
            window.setBackgroundDrawable(ColorDrawable(initSpec.bgPrimary))
        }
        setContentView(R.layout.activity_main)

        repository = AppRepository(this)
        favoritesStore = FavoritesStore(this)
        iconCache = IconCache(this)
        iconPackManager = IconPackManager(this)

        bindViews()
        insetsController = WindowCompat.getInsetsController(window, rootContainer)
        insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        mediaHudController = MediaHudController(
            context = this,
            cardView = mediaHudCard,
            ivArt = ivMediaArt,
            tvTitle = tvMediaTitle,
            tvArtist = tvMediaArtist,
            btnPlayPause = btnMediaPlayPause,
            btnNext = btnMediaNext,
            progressBar = mediaProgressBar
        )
        setupInsets()
        setupLists()
        setupInteractions()
        setupGestures()
        applyVisualPreferences()
        syncWallpaperIfNeeded()
        updateDateHeader()
        updateSummaryCard()
        updateNoteCard()
        syncStackWidgets()
        updateMediaPermissionPill()

        repository.registerCallback(packageCallback)
        reloadApps()

        val currentVersion = BuildConfig.VERSION_CODE
        if (prefsStore.lastSeenVersionCode < currentVersion) {
            prefsStore.lastSeenVersionCode = currentVersion
            startActivity(Intent(this, WhatsNewActivity::class.java))
        }
    }

    override fun onStart() {
        super.onStart()
        mediaHudController.start()
        NotificationStore.addListener(notifListener)
        registerReceiver(timeTickReceiver, IntentFilter(Intent.ACTION_TIME_TICK))
    }

    override fun onResume() {
        super.onResume()
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        val nowSystemWallpaper = prefsStore.wallpaperSource == PrefsStore.WallpaperSource.SYSTEM
        if (nowSystemWallpaper != initialIsSystemWallpaper) {
            recreate()
            return
        }
        multiClockView.refreshTime()
        updateDateHeader()
        updateSummaryCard()
        updateNoteCard()
        syncStackWidgets()
        applyVisualPreferences()
        syncWallpaperIfNeeded()
        updateMediaPermissionPill()
        checkUsageBreaker()
        if (!showingAllApps) {
            setStatusBarShown(!prefsStore.hideStatusBarInFavorites)
        }
        syncIconPackIfNeeded()
        if (rawAllApps.isNotEmpty()) {
            applyHiddenFilterAndRefresh()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (newConfig.orientation != Configuration.ORIENTATION_PORTRAIT) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            if (::rootContainer.isInitialized) {
                ViewCompat.requestApplyInsets(rootContainer)
            }
        }
    }

    override fun onStop() {
        mediaHudController.stop()
        NotificationStore.removeListener(notifListener)
        try {
            unregisterReceiver(timeTickReceiver)
        } catch (_: Throwable) {
        }
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (folderPopupOverlay.visibility == View.VISIBLE) {
            folderPopupOverlay.visibility = View.GONE
        }
        if (popupOverlay.visibility == View.VISIBLE) {
            popupOverlay.visibility = View.GONE
        }
        if (searchOverlay.visibility == View.VISIBLE) {
            closeSearch()
        }
        showFavoritesMode()
    }

    override fun onDestroy() {
        repository.unregisterCallback(packageCallback)
        mediaHudController.stop()
        scope.cancel()
        launcherWallpaperView.setImageDrawable(null)
        galleryWallpaperBitmap?.recycle()
        galleryWallpaperBitmap = null
        super.onDestroy()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            iconCache.trimHalf()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            folderPopupOverlay.visibility == View.VISIBLE -> folderPopupOverlay.visibility = View.GONE
            popupOverlay.visibility == View.VISIBLE -> popupOverlay.visibility = View.GONE
            searchOverlay.visibility == View.VISIBLE -> closeSearch()
            showingAllApps -> showFavoritesMode()
        }
    }

    private fun bindViews() {
        rootContainer = findViewById(R.id.rootContainer)
        launcherWallpaperView = findViewById(R.id.launcherWallpaperView)
        scrimOverlay = findViewById(R.id.scrimOverlay)
        homeContent = findViewById(R.id.homeContent)
        headerContainer = findViewById(R.id.headerContainer)
        multiClockView = findViewById(R.id.multiClockView)
        tvDateLine = findViewById(R.id.tvDateLine)
        usageBreakerBanner = findViewById(R.id.usageBreakerBanner)
        tvUsageBreakerText = findViewById(R.id.tvUsageBreakerText)
        btnDismissUsageBreaker = findViewById(R.id.btnDismissUsageBreaker)
        widgetStackContainer = findViewById(R.id.widgetStackContainer)
        widgetStackFrame = findViewById(R.id.widgetStackFrame)
        stackPageMedia = findViewById(R.id.stackPageMedia)
        stackPageSummary = findViewById(R.id.stackPageSummary)
        tvSummaryGreeting = findViewById(R.id.tvSummaryGreeting)
        tvSummarySub = findViewById(R.id.tvSummarySub)
        stackPageNotes = findViewById(R.id.stackPageNotes)
        tvNoteTitle = findViewById(R.id.tvNoteTitle)
        tvNoteContent = findViewById(R.id.tvNoteContent)
        stackPageTools = findViewById(R.id.stackPageTools)
        btnToolCamera = findViewById(R.id.btnToolCamera)
        btnToolAlarm = findViewById(R.id.btnToolAlarm)
        btnToolSettings = findViewById(R.id.btnToolSettings)
        btnToolEditStack = findViewById(R.id.btnToolEditStack)
        dotWrap0 = findViewById(R.id.dotWrap0)
        dotWrap1 = findViewById(R.id.dotWrap1)
        dotWrap2 = findViewById(R.id.dotWrap2)
        dotWrap3 = findViewById(R.id.dotWrap3)
        dotStack0 = findViewById(R.id.dotStack0)
        dotStack1 = findViewById(R.id.dotStack1)
        dotStack2 = findViewById(R.id.dotStack2)
        dotStack3 = findViewById(R.id.dotStack3)
        mediaPermissionPill = findViewById(R.id.mediaPermissionPill)
        tvMediaPermissionPrompt = findViewById(R.id.tvMediaPermissionPrompt)
        btnDismissMediaPermission = findViewById(R.id.btnDismissMediaPermission)
        mediaHudCard = findViewById(R.id.mediaHudCard)
        ivMediaArt = findViewById(R.id.ivMediaArt)
        tvMediaTitle = findViewById(R.id.tvMediaTitle)
        tvMediaArtist = findViewById(R.id.tvMediaArtist)
        btnMediaPlayPause = findViewById(R.id.btnMediaPlayPause)
        btnMediaNext = findViewById(R.id.btnMediaNext)
        mediaProgressBar = findViewById(R.id.mediaProgressBar)
        dividerLine = findViewById(R.id.dividerLine)

        rvApps = findViewById(R.id.rvApps)
        tvSectionLabel = findViewById(R.id.tvSectionLabel)
        tvBackToFav = findViewById(R.id.tvBackToFav)
        waveAlphabet = findViewById(R.id.waveAlphabet)
        leftAlphabetTouchZone = findViewById(R.id.leftAlphabetTouchZone)

        searchOverlay = findViewById(R.id.searchOverlay)
        rvSearchResults = findViewById(R.id.rvSearchResults)
        etSearch = findViewById(R.id.etSearch)
        btnClearSearch = findViewById(R.id.btnClearSearch)
        tvSearchSectionLabel = findViewById(R.id.tvSearchSectionLabel)
        calcCard = findViewById(R.id.calcCard)
        tvCalcExpr = findViewById(R.id.tvCalcExpr)
        tvCalcResult = findViewById(R.id.tvCalcResult)
        btnWebSearch = findViewById(R.id.btnWebSearch)
        tvWebSearchLabel = findViewById(R.id.tvWebSearchLabel)

        popupOverlay = findViewById(R.id.popupOverlay)
        ivPopupIcon = findViewById(R.id.ivPopupIcon)
        tvPopupTitle = findViewById(R.id.tvPopupTitle)
        btnPopupFavorite = findViewById(R.id.btnPopupFavorite)
        btnPopupFolder = findViewById(R.id.btnPopupFolder)
        popupShortcutsContainer = findViewById(R.id.popupShortcutsContainer)
        btnPopupAppInfo = findViewById(R.id.btnPopupAppInfo)
        btnPopupHide = findViewById(R.id.btnPopupHide)

        folderPopupOverlay = findViewById(R.id.folderPopupOverlay)
        tvFolderPopupTitle = findViewById(R.id.tvFolderPopupTitle)
        folderAppsContainer = findViewById(R.id.folderAppsContainer)
    }

    private fun setupInsets() {
        val dp = resources.displayMetrics.density
        topBreathingPx = (resources.displayMetrics.heightPixels * 0.18f)
            .toInt()
            .coerceIn((120 * dp).toInt(), (160 * dp).toInt())
        ViewCompat.setOnApplyWindowInsetsListener(rootContainer) { _, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            if (sys.top > 0) {
                sysTopInset = sys.top
            }
            sysBottomInset = sys.bottom
            val targetTop = if (showingAllApps) {
                sysTopInset + (8 * dp).toInt()
            } else {
                sysTopInset + topBreathingPx
            }
            homeContent.setPadding(
                (24 * dp).toInt(),
                targetTop,
                (52 * dp).toInt(),
                sysBottomInset + (12 * dp).toInt()
            )
            val alphaTop = sysTopInset + (120 * dp).toInt()
            val alphaBottom = sysBottomInset + (22 * dp).toInt()
            waveAlphabet.setPadding(0, alphaTop, 0, alphaBottom)
            leftAlphabetTouchZone.setPadding(0, alphaTop, 0, alphaBottom)
            val bottomSearchPad = maxOf(sys.bottom, ime.bottom) + (12 * dp).toInt()
            searchOverlay.setPadding(
                (20 * dp).toInt(),
                sys.top + (16 * dp).toInt(),
                (20 * dp).toInt(),
                bottomSearchPad
            )
            insets
        }
    }

    private fun setupLists() {
        homeAdapter = AppAdapter(
            scope = scope,
            iconCache = iconCache,
            onClick = { launchApp(it) },
            onLongClick = { showAppPopup(it) },
            onFolderClick = { showFolderPopup(it) }
        )
        homeLayoutManager = LinearLayoutManager(this)
        rvApps.layoutManager = homeLayoutManager
        rvApps.setHasFixedSize(true)
        rvApps.setItemViewCacheSize(10)
        rvApps.itemAnimator = null
        rvApps.adapter = homeAdapter
        rvApps.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    for (i in 0 until recyclerView.childCount) {
                        val child = recyclerView.getChildAt(i) ?: continue
                        child.animate().cancel()
                        child.alpha = 1f
                        child.translationY = 0f
                    }
                }
            }
        })

        searchAdapter = AppAdapter(
            scope = scope,
            iconCache = iconCache,
            onClick = {
                closeSearch()
                launchApp(it)
            },
            onLongClick = {
                closeSearch()
                showAppPopup(it)
            }
        )
        rvSearchResults.layoutManager = LinearLayoutManager(this)
        rvSearchResults.itemAnimator = null
        rvSearchResults.adapter = searchAdapter
    }

    private fun setupInteractions() {
        waveAlphabet.onLetterSelected = { letter ->
            showingAllApps = true
            enterAllAppsHeaderLayout()
            tvBackToFav.visibility = View.VISIBLE
            tvSectionLabel.text = "TODOS OS APPS • $letter"
            val dp = resources.displayMetrics.density
            val targetPad = (rvApps.height * 0.20f).toInt().coerceAtLeast((6 * dp).toInt())
            if (rvApps.paddingTop != targetPad) {
                rvApps.setPadding(rvApps.paddingLeft, targetPad, rvApps.paddingRight, rvApps.paddingBottom)
            }
            val groupItems = letterScrubGroups[letter] ?: emptyList()
            homeAdapter.submitDrawerItems(groupItems, favoritesStore.getFavoriteKeys(), NotificationStore.getSnapshot(), false)
            homeLayoutManager.scrollToPositionWithOffset(0, 0)
        }

        waveAlphabet.onLetterReleased = { letter ->
            showingAllApps = true
            enterAllAppsHeaderLayout()
            tvBackToFav.visibility = View.VISIBLE
            tvSectionLabel.text = "TODOS OS APPS"
            val dp = resources.displayMetrics.density
            val normalTopPad = (6 * dp).toInt()
            if (rvApps.paddingTop != normalTopPad) {
                rvApps.setPadding(rvApps.paddingLeft, normalTopPad, rvApps.paddingRight, rvApps.paddingBottom)
            }
            homeAdapter.submitDrawerItems(fullDrawerItems, favoritesStore.getFavoriteKeys(), NotificationStore.getSnapshot(), false)
            val targetIdx = if (letter != null) letterHeaderIndices[letter] ?: -1 else -1
            if (targetIdx >= 0) {
                val offsetPx = (rvApps.height * 0.20f).toInt()
                homeLayoutManager.scrollToPositionWithOffset(targetIdx, offsetPx)
                if (letter != null) {
                    animateDrawerRelease(letter)
                }
            }
        }

        leftAlphabetTouchZone.setOnTouchListener { _, event ->
            waveAlphabet.handleExternalTouch(event.y, event.actionMasked)
        }

        tvBackToFav.setOnClickListener {
            showFavoritesMode()
        }

        btnClearSearch.setOnClickListener {
            etSearch.setText("")
        }

        btnWebSearch.setOnClickListener {
            val q = currentSearchQuery
            if (q.isNotEmpty()) {
                closeSearch()
                try {
                    val intent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/search?q=" + Uri.encode(q))
                    )
                    startActivity(intent)
                } catch (_: Throwable) {
                }
            }
        }

        findViewById<View>(R.id.btnCloseSearch).setOnClickListener {
            closeSearch()
        }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterSearch(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        popupOverlay.setOnClickListener {
            popupOverlay.visibility = View.GONE
        }

        folderPopupOverlay.setOnClickListener {
            folderPopupOverlay.visibility = View.GONE
        }

        btnDismissUsageBreaker.setOnClickListener {
            usageBreakerBanner.visibility = View.GONE
            prefsStore.lastOpenedBreakerPkg = null
        }

        stackPageSummary.setOnClickListener {
            try {
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
                startActivity(intent)
            } catch (_: Throwable) {
            }
        }

        stackPageNotes.setOnClickListener {
            showQuickNoteDialog()
        }

        btnToolCamera.setOnClickListener {
            try {
                startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            } catch (_: Throwable) {
            }
        }
        btnToolAlarm.setOnClickListener {
            try {
                startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS))
            } catch (_: Throwable) {
            }
        }
        btnToolSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        btnToolEditStack.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        dotWrap0.setOnClickListener { jumpToStackPage(0) }
        dotWrap1.setOnClickListener { jumpToStackPage(1) }
        dotWrap2.setOnClickListener { jumpToStackPage(2) }
        dotWrap3.setOnClickListener { jumpToStackPage(3) }

        widgetStackFrame.onSwipeNext = {
            val count = enabledStackWidgets.size
            if (count > 1) {
                switchStackPage((currentStackPage + 1) % count, 1)
            }
        }
        widgetStackFrame.onSwipePrev = {
            val count = enabledStackWidgets.size
            if (count > 1) {
                switchStackPage((currentStackPage - 1 + count) % count, -1)
            }
        }

        tvMediaPermissionPrompt.setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (_: Throwable) {
            }
        }

        btnDismissMediaPermission.setOnClickListener {
            prefsStore.mediaPermissionDismissed = true
            mediaPermissionPill.visibility = View.GONE
        }
    }

    private fun setupGestures() {
        val dp = resources.displayMetrics.density
        val minSwipeDist = 90f * dp
        val minVelocity = 1000f

        val emptyAreaDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onDoubleTap(e: MotionEvent): Boolean {
                handleDoubleTapLockScreen()
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 != null && (e1.y - e2.y) > minSwipeDist && velocityY < -minVelocity) {
                    openSearch()
                    return true
                }
                return false
            }
        })

        headerContainer.setOnTouchListener { _, event ->
            emptyAreaDetector.onTouchEvent(event)
            true
        }

        homeContent.setOnTouchListener { _, event ->
            emptyAreaDetector.onTouchEvent(event)
            true
        }

        val flingSearchDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 != null &&
                    !rvApps.canScrollVertically(1) &&
                    (e1.y - e2.y) > minSwipeDist &&
                    velocityY < -minVelocity
                ) {
                    openSearch()
                    return true
                }
                return false
            }
        })

        var startedOnEmpty = false
        rvApps.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                startedOnEmpty = rvApps.findChildViewUnder(event.x, event.y) == null
            }
            if (startedOnEmpty) {
                emptyAreaDetector.onTouchEvent(event)
            } else {
                flingSearchDetector.onTouchEvent(event)
            }
            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                startedOnEmpty = false
            }
            false
        }

        val searchCloseDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 != null && (e1.y - e2.y) > minSwipeDist && velocityY < -minVelocity) {
                    closeSearch()
                    showFavoritesMode()
                    return true
                }
                return false
            }
        })

        searchOverlay.setOnTouchListener { _, event ->
            searchCloseDetector.onTouchEvent(event)
            true
        }

        val searchListCloseDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 != null &&
                    !rvSearchResults.canScrollVertically(1) &&
                    (e1.y - e2.y) > minSwipeDist &&
                    velocityY < -minVelocity
                ) {
                    closeSearch()
                    showFavoritesMode()
                    return true
                }
                return false
            }
        })

        rvSearchResults.setOnTouchListener { _, event ->
            searchListCloseDetector.onTouchEvent(event)
            false
        }
    }

    private fun handleDoubleTapLockScreen() {
        val service = ScreenLockAccessibilityService.instance
        if (service != null && ScreenLockAccessibilityService.isEnabled(this)) {
            if (service.lockScreenNow()) return
        }
        showLockAccessibilityModal()
    }

    private fun showLockAccessibilityModal() {
        if (isFinishing || isDestroyed) return
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Bloquear tela com duplo toque")
            .setMessage(
                "Para bloquear a tela com dois toques na área vazia da Home, " +
                    "o AincradLauncher precisa da permissão de Acessibilidade apenas para executar o comando de bloqueio.\n\n" +
                    "Nenhum conteúdo da sua tela ou digitação é lido ou coletado."
            )
            .setPositiveButton("Ativar") { _, _ ->
                try {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                } catch (_: Throwable) {
                }
            }
            .setNegativeButton("Manter desativado", null)
            .show()
    }

    private fun animateDrawerRelease(selectedLetter: Char) {
        val duration = prefsStore.drawerReleaseAnimMs.toLong()
        val dp = resources.displayMetrics.density
        rvApps.post {
            if (isFinishing || isDestroyed) return@post
            val count = rvApps.childCount
            if (duration <= 0L) {
                for (i in 0 until count) {
                    val child = rvApps.getChildAt(i) ?: continue
                    child.animate().cancel()
                    child.alpha = 1f
                    child.translationY = 0f
                }
                return@post
            }

            var firstGroupIdx = Int.MAX_VALUE
            var lastGroupIdx = -1

            for (i in 0 until count) {
                val child = rvApps.getChildAt(i) ?: continue
                val pos = rvApps.getChildAdapterPosition(child)
                val item = homeAdapter.getItemAt(pos)
                val belongs = when (item) {
                    is AppListItem.Header -> item.letter == selectedLetter
                    is AppListItem.App -> item.entry.firstLetter == selectedLetter
                    is AppListItem.Folder -> false
                    null -> false
                }
                if (belongs) {
                    if (i < firstGroupIdx) firstGroupIdx = i
                    if (i > lastGroupIdx) lastGroupIdx = i
                }
            }

            for (i in 0 until count) {
                val child = rvApps.getChildAt(i) ?: continue
                child.animate().cancel()
                if (i in firstGroupIdx..lastGroupIdx) {
                    child.alpha = 1f
                    child.translationY = 0f
                } else {
                    val fromY = if (i < firstGroupIdx) -24f * dp else 24f * dp
                    child.alpha = 0f
                    child.translationY = fromY
                    child.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setDuration(duration)
                        .setInterpolator(emphasizedDecelerate)
                        .start()
                }
            }
        }
    }

    private fun applyVisualPreferences() {
        val theme = prefsStore.themeMode
        val fontStyle = prefsStore.fontStyle
        val themeChanged = theme != lastAppliedTheme
        val fontChanged = fontStyle != lastAppliedFontStyle
        val spec = LauncherThemes.resolve(this, theme)
        val scrimPct = prefsStore.scrimOpacity
        if (themeChanged || scrimPct != lastAppliedScrim) {
            lastAppliedTheme = theme
            lastAppliedScrim = scrimPct

            val alphaTop = ((scrimPct * 0.55f) * 2.55f).toInt().coerceIn(0, 230)
            val alphaBottom = (scrimPct * 2.55f).toInt().coerceIn(0, 240)
            val baseRgb = spec.scrimBaseRgb

            scrimColors[0] = Color.argb(alphaTop, Color.red(baseRgb), Color.green(baseRgb), Color.blue(baseRgb))
            scrimColors[1] = Color.argb(alphaBottom, Color.red(baseRgb), Color.green(baseRgb), Color.blue(baseRgb))
            scrimDrawable.colors = scrimColors
            if (scrimOverlay.background !== scrimDrawable) {
                scrimOverlay.background = scrimDrawable
            }
            if (themeChanged && !initialIsSystemWallpaper) {
                window.setBackgroundDrawable(ColorDrawable(spec.bgPrimary))
            }
        }

        val accent = spec.accent
        val clockStyle = prefsStore.clockStyle
        val clockChanged = clockStyle != lastAppliedClockStyle
        if (themeChanged || fontChanged || clockChanged) {
            lastAppliedFontStyle = fontStyle
            lastAppliedClockStyle = clockStyle
            val primaryText = spec.textPrimary
            val secondaryText = spec.textSecondary
            val dividerColor = spec.dividerColor
            val waveBaseText = spec.waveBaseText
            val tf = fontStyle.toTypeface()

            multiClockView.setStyle(clockStyle)
            multiClockView.setColors(primaryText, secondaryText, accent)
            multiClockView.setClockTypeface(tf)
            if (clockStyle == ClockStyle.HIDDEN) {
                multiClockView.visibility = View.GONE
                tvDateLine.visibility = View.GONE
            } else {
                multiClockView.visibility = View.VISIBLE
                tvDateLine.visibility = View.VISIBLE
            }

            tvDateLine.setTextColor(secondaryText)
            tvDateLine.typeface = tf
            tvSectionLabel.setTextColor(accent)
            tvSectionLabel.typeface = Typeface.create(tf, Typeface.BOLD)
            tvBackToFav.setTextColor(secondaryText)
            tvBackToFav.typeface = tf
            tvSearchSectionLabel.setTextColor(accent)
            tvSearchSectionLabel.typeface = Typeface.create(tf, Typeface.BOLD)
            tvSummaryGreeting.setTextColor(primaryText)
            tvSummaryGreeting.typeface = Typeface.create(tf, Typeface.BOLD)
            tvSummarySub.setTextColor(secondaryText)
            tvSummarySub.typeface = tf
            tvNoteTitle.setTextColor(accent)
            tvNoteContent.setTextColor(primaryText)
            tvNoteContent.typeface = tf
            btnToolCamera.setTextColor(primaryText)
            btnToolCamera.typeface = tf
            btnToolAlarm.setTextColor(primaryText)
            btnToolAlarm.typeface = tf
            btnToolSettings.setTextColor(primaryText)
            btnToolSettings.typeface = tf
            btnToolEditStack.setTextColor(accent)
            btnToolEditStack.typeface = Typeface.create(tf, Typeface.BOLD)
            updateStackDots(accent, secondaryText)
            dividerLine.setBackgroundColor(dividerColor)
            waveAlphabet.setThemeColors(waveBaseText, accent)
            waveAlphabet.setThemeTypeface(tf)
            homeAdapter.setThemeStyle(primaryText, secondaryText, accent, tf)
            searchAdapter.setThemeStyle(primaryText, secondaryText, accent, tf)
            mediaHudController.applyThemeColors(primaryText, secondaryText, accent)
        }
        mediaHudController.setEnabled(prefsStore.mediaWidgetEnabled)

        val desiredStyle = prefsStore.iconStyle
        if (lastAppliedIconStyle != desiredStyle) {
            lastAppliedIconStyle = desiredStyle
        }
        iconCache.setIconStyle(desiredStyle, accent)
    }

    private fun syncWallpaperIfNeeded() {
        val version = prefsStore.wallpaperVersion
        if (version == lastAppliedWallpaperVersion) return
        lastAppliedWallpaperVersion = version

        wallpaperLoadJob?.cancel()
        when (prefsStore.wallpaperSource) {
            PrefsStore.WallpaperSource.SYSTEM -> {
                launcherWallpaperView.visibility = View.GONE
                launcherWallpaperView.setImageDrawable(null)
                galleryWallpaperBitmap?.recycle()
                galleryWallpaperBitmap = null
            }
            PrefsStore.WallpaperSource.PRESET -> {
                launcherWallpaperView.visibility = View.VISIBLE
                val preset = WallpaperPresets.Preset.fromName(prefsStore.wallpaperPreset)
                launcherWallpaperView.setImageDrawable(WallpaperPresets.createPresetDrawable(preset))
                galleryWallpaperBitmap?.recycle()
                galleryWallpaperBitmap = null
            }
            PrefsStore.WallpaperSource.GALLERY -> {
                launcherWallpaperView.visibility = View.VISIBLE
                wallpaperLoadJob = scope.launch {
                    val bmp = WallpaperPresets.loadGalleryWallpaper(this@MainActivity)
                    if (isFinishing || isDestroyed) {
                        bmp?.recycle()
                        return@launch
                    }
                    if (bmp != null) {
                        launcherWallpaperView.setImageBitmap(bmp)
                        if (galleryWallpaperBitmap !== bmp) {
                            galleryWallpaperBitmap?.recycle()
                            galleryWallpaperBitmap = bmp
                        }
                    } else {
                        val fallback = WallpaperPresets.Preset.AINCRAD_GRID
                        launcherWallpaperView.setImageDrawable(WallpaperPresets.createPresetDrawable(fallback))
                        galleryWallpaperBitmap?.recycle()
                        galleryWallpaperBitmap = null
                    }
                }
            }
        }
    }

    private fun updateMediaPermissionPill() {
        val shouldShow = prefsStore.mediaWidgetEnabled &&
            !MediaNotificationListenerService.isEnabled(this) &&
            !prefsStore.mediaPermissionDismissed
        mediaPermissionPill.visibility = if (shouldShow) View.VISIBLE else View.GONE
    }

    private fun updateDateHeader() {
        val dateText = dateFormat.format(Date()).uppercase(localePtBr)
        tvDateLine.text = "$dateText • AINCRAD HUD"
    }

    private fun reloadApps() {
        scope.launch {
            val loaded = repository.loadAllApps()
            rawAllApps = loaded
            favoritesStore.ensureDefaults(loaded)
            syncIconPackIfNeeded(forceReload = true)
            applyHiddenFilterAndRefresh()
        }
    }

    private fun syncIconPackIfNeeded(forceReload: Boolean = false) {
        val targetPack = prefsStore.iconPackPackage
        if (!forceReload && targetPack == appliedIconPack) return
        if (rawAllApps.isEmpty()) return

        appliedIconPack = targetPack
        if (targetPack == null) {
            iconCache.setIconPack(null, emptyMap())
            refreshCurrentList()
            return
        }

        scope.launch {
            val components = rawAllApps.map { it.componentName }.toSet()
            val filterMap = iconPackManager.loadAppFilterForInstalled(targetPack, components)
            iconCache.setIconPack(targetPack, filterMap)
            refreshCurrentList()
        }
    }

    private fun applyHiddenFilterAndRefresh() {
        val hidden = prefsStore.getHiddenApps()
        allApps = rawAllApps.filter { !hidden.contains(it.key) }
        rebuildDrawerStructures()
        refreshCurrentList()
    }

    private fun rebuildDrawerStructures() {
        val full = ArrayList<AppListItem>(allApps.size + 28)
        letterHeaderIndices.clear()
        letterScrubGroups.clear()

        var currentLetter: Char? = null
        var currentGroup: ArrayList<AppListItem>? = null

        for (app in allApps) {
            val ch = app.firstLetter
            if (ch != currentLetter) {
                currentLetter = ch
                val header = AppListItem.Header(ch)
                letterHeaderIndices[ch] = full.size
                full.add(header)

                val group = ArrayList<AppListItem>(8)
                group.add(header)
                letterScrubGroups[ch] = group
                currentGroup = group
            }
            val item = AppListItem.App(app)
            full.add(item)
            currentGroup?.add(item)
        }
        fullDrawerItems = full
    }

    private fun refreshCurrentList() {
        if (showingAllApps) {
            homeAdapter.submitDrawerItems(fullDrawerItems, favoritesStore.getFavoriteKeys(), NotificationStore.getSnapshot(), false)
        } else {
            showFavoritesMode()
        }
    }

    private fun setStatusBarShown(show: Boolean) {
        if (statusBarShown == show) return
        statusBarShown = show
        if (show) {
            insetsController.show(WindowInsetsCompat.Type.statusBars())
        } else {
            insetsController.hide(WindowInsetsCompat.Type.statusBars())
        }
    }

    private fun enterAllAppsHeaderLayout() {
        setStatusBarShown(true)
        if (headerContainer.visibility != View.GONE) {
            headerContainer.visibility = View.GONE
        }
        if (widgetStackContainer.visibility != View.GONE) {
            widgetStackContainer.visibility = View.GONE
        }
        if (usageBreakerBanner.visibility != View.GONE) {
            usageBreakerBanner.visibility = View.GONE
        }
        val dp = resources.displayMetrics.density
        val targetTop = sysTopInset + (8 * dp).toInt()
        if (homeContent.paddingTop != targetTop) {
            homeContent.setPadding(
                (24 * dp).toInt(),
                targetTop,
                (52 * dp).toInt(),
                sysBottomInset + (12 * dp).toInt()
            )
        }
    }

    private fun restoreFavoritesHeaderLayout() {
        if (headerContainer.visibility != View.VISIBLE) {
            headerContainer.visibility = View.VISIBLE
        }
        if (enabledStackWidgets.isNotEmpty() && widgetStackContainer.visibility != View.VISIBLE) {
            widgetStackContainer.visibility = View.VISIBLE
        }
        val isHiddenClock = prefsStore.clockStyle == ClockStyle.HIDDEN
        multiClockView.visibility = if (isHiddenClock) View.GONE else View.VISIBLE
        tvDateLine.visibility = if (isHiddenClock) View.GONE else View.VISIBLE

        val dp = resources.displayMetrics.density
        val targetTop = sysTopInset + topBreathingPx
        if (homeContent.paddingTop != targetTop) {
            homeContent.setPadding(
                (24 * dp).toInt(),
                targetTop,
                (52 * dp).toInt(),
                sysBottomInset + (12 * dp).toInt()
            )
        }
    }

    private fun showAllAppsMode() {
        showingAllApps = true
        enterAllAppsHeaderLayout()
        val dp = resources.displayMetrics.density
        val normalTopPad = (6 * dp).toInt()
        if (rvApps.paddingTop != normalTopPad) {
            rvApps.setPadding(rvApps.paddingLeft, normalTopPad, rvApps.paddingRight, rvApps.paddingBottom)
        }
        tvBackToFav.visibility = View.VISIBLE
        tvSectionLabel.text = "TODOS OS APPS"
        homeAdapter.submitDrawerItems(fullDrawerItems, favoritesStore.getFavoriteKeys(), NotificationStore.getSnapshot(), false)
    }

    private fun showFavoritesMode() {
        showingAllApps = false
        setStatusBarShown(!prefsStore.hideStatusBarInFavorites)
        restoreFavoritesHeaderLayout()
        val dp = resources.displayMetrics.density
        val normalTopPad = (6 * dp).toInt()
        if (rvApps.paddingTop != normalTopPad) {
            rvApps.setPadding(rvApps.paddingLeft, normalTopPad, rvApps.paddingRight, rvApps.paddingBottom)
        }
        tvSectionLabel.text = "FAVORITOS"
        tvBackToFav.visibility = View.GONE
        val favKeys = favoritesStore.getFavoriteKeys()
        val folders = prefsStore.getFolders()
        val folderedKeys = prefsStore.getFolderedAppKeys()
        val favApps = allApps.filter { favKeys.contains(it.key) && !folderedKeys.contains(it.key) }

        val items = ArrayList<AppListItem>(folders.size + favApps.size + 6)
        for (folder in folders) {
            items.add(AppListItem.Folder(folder))
        }
        val effectiveApps = if (favApps.isNotEmpty() || folders.isNotEmpty()) favApps else allApps.take(6)
        for (app in effectiveApps) {
            items.add(AppListItem.App(app))
        }
        homeAdapter.submitDrawerItems(
            items,
            favKeys,
            NotificationStore.getSnapshot(),
            prefsStore.inlineNotificationsEnabled
        )
        homeLayoutManager.scrollToPositionWithOffset(0, 0)
    }

    private fun launchApp(entry: AppEntry) {
        if (prefsStore.usageBreakerEnabled && prefsStore.getUsageBreakerApps().contains(entry.packageName)) {
            prefsStore.lastOpenedBreakerPkg = entry.packageName
            prefsStore.lastOpenedBreakerTimeMs = System.currentTimeMillis()
        }
        repository.launch(entry)
    }

    private fun checkUsageBreaker() {
        if (!prefsStore.usageBreakerEnabled) {
            usageBreakerBanner.visibility = View.GONE
            return
        }
        val pkg = prefsStore.lastOpenedBreakerPkg ?: return
        val startedMs = prefsStore.lastOpenedBreakerTimeMs
        if (startedMs <= 0L) return
        val elapsedMin = (System.currentTimeMillis() - startedMs) / 60_000L
        if (elapsedMin >= prefsStore.usageBreakerMinutes) {
            val appName = rawAllApps.firstOrNull { it.packageName == pkg }?.label ?: pkg
            tvUsageBreakerText.text = "Você usou $appName por ${elapsedMin} min • Que tal uma pausa?"
            usageBreakerBanner.visibility = View.VISIBLE
            prefsStore.lastOpenedBreakerPkg = null
        }
    }

    private fun pageViewForType(type: PrefsStore.StackWidgetType): View = when (type) {
        PrefsStore.StackWidgetType.MEDIA -> stackPageMedia
        PrefsStore.StackWidgetType.SUMMARY -> stackPageSummary
        PrefsStore.StackWidgetType.NOTES -> stackPageNotes
        PrefsStore.StackWidgetType.QUICK_TOOLS -> stackPageTools
    }

    private fun syncStackWidgets() {
        enabledStackWidgets = prefsStore.getEnabledStackWidgets()
        if (enabledStackWidgets.isEmpty()) {
            widgetStackContainer.visibility = View.GONE
            return
        }
        if (!showingAllApps) {
            widgetStackContainer.visibility = View.VISIBLE
        }
        if (currentStackPage !in enabledStackWidgets.indices) {
            currentStackPage = 0
        }

        val activeType = enabledStackWidgets[currentStackPage]
        for (type in PrefsStore.StackWidgetType.entries) {
            val v = pageViewForType(type)
            v.animate().cancel()
            v.alpha = 1f
            v.translationX = 0f
            v.visibility = if (type == activeType) View.VISIBLE else View.GONE
        }

        val wraps = arrayOf(dotWrap0, dotWrap1, dotWrap2, dotWrap3)
        for (i in wraps.indices) {
            wraps[i].visibility = if (enabledStackWidgets.size > 1 && i < enabledStackWidgets.size) View.VISIBLE else View.GONE
        }
        val spec = LauncherThemes.resolve(this, prefsStore.themeMode)
        updateStackDots(spec.accent, spec.textSecondary)
    }

    private fun jumpToStackPage(index: Int) {
        if (index !in enabledStackWidgets.indices || index == currentStackPage) return
        val dir = if (index > currentStackPage) 1 else -1
        switchStackPage(index, dir)
    }

    private fun switchStackPage(nextPage: Int, dir: Int) {
        if (nextPage !in enabledStackWidgets.indices || nextPage == currentStackPage) return
        currentStackPage = nextPage
        val dp = resources.displayMetrics.density
        val activeType = enabledStackWidgets[nextPage]
        for (type in PrefsStore.StackWidgetType.entries) {
            val v = pageViewForType(type)
            v.animate().cancel()
            if (type == activeType) {
                v.visibility = View.VISIBLE
                v.alpha = 0f
                v.translationX = dir * 32f * dp
                v.animate()
                    .alpha(1f)
                    .translationX(0f)
                    .setDuration(180L)
                    .setInterpolator(decelerateInterpolator)
                    .start()
            } else {
                v.visibility = View.GONE
            }
        }
        val spec = LauncherThemes.resolve(this, prefsStore.themeMode)
        updateStackDots(spec.accent, spec.textSecondary)
    }

    private fun updateStackDots(accent: Int, secondary: Int) {
        val dots = arrayOf(dotStack0, dotStack1, dotStack2, dotStack3)
        for (i in dots.indices) {
            dots[i].backgroundTintList = ColorStateList.valueOf(if (currentStackPage == i) accent else secondary)
            dots[i].alpha = if (currentStackPage == i) 1f else 0.4f
        }
    }

    private fun updateSummaryCard() {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val greeting = when {
            hour < 12 -> "Bom dia"
            hour < 18 -> "Boa tarde"
            else -> "Boa noite"
        }
        val bm = getSystemService(BatteryManager::class.java)
        val battery = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        tvSummaryGreeting.text = if (battery in 0..100) "$greeting • Bateria $battery%" else greeting
    }

    private fun updateNoteCard() {
        val note = prefsStore.quickNote.trim()
        tvNoteContent.text = if (note.isNotEmpty()) note else "Toque para escrever um lembrete..."
    }

    private fun showQuickNoteDialog() {
        val input = EditText(this).apply {
            setText(prefsStore.quickNote)
            hint = "Digite uma nota rápida..."
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Notas Rápidas")
            .setView(input)
            .setPositiveButton("Salvar") { _, _ ->
                prefsStore.quickNote = input.text?.toString().orEmpty()
                updateNoteCard()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun openSearch() {
        searchOverlay.visibility = View.VISIBLE
        etSearch.setText("")
        filterSearch("")
        etSearch.requestFocus()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showSoftInput(etSearch, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun closeSearch() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(etSearch.windowToken, 0)
        searchOverlay.visibility = View.GONE
    }

    private fun filterSearch(query: String) {
        val q = query.trim()
        currentSearchQuery = q
        btnClearSearch.visibility = if (query.isNotEmpty()) View.VISIBLE else View.GONE
        tvSearchSectionLabel.text = if (q.isEmpty()) "APPS" else "RESULTADOS"

        if (q.isNotEmpty()) {
            btnWebSearch.visibility = View.VISIBLE
            tvWebSearchLabel.text = "Pesquisar na web por '$q'"
        } else {
            btnWebSearch.visibility = View.GONE
        }

        val mathResult = QuickMath.evaluate(q)
        if (mathResult != null) {
            calcCard.visibility = View.VISIBLE
            tvCalcExpr.text = q
            tvCalcResult.text = "= $mathResult"
        } else {
            calcCard.visibility = View.GONE
        }

        val filtered = if (q.isEmpty()) {
            allApps.take(8)
        } else {
            val lower = q.lowercase(localePtBr)
            allApps.filter { it.label.lowercase(localePtBr).contains(lower) }.take(12)
        }
        searchAdapter.submitList(filtered, favoritesStore.getFavoriteKeys())
    }

    private fun showAppPopup(entry: AppEntry) {
        tvPopupTitle.text = entry.label
        val cached = iconCache.getCached(entry.key)
        ivPopupIcon.setImageBitmap(cached)

        val isFav = favoritesStore.getFavoriteKeys().contains(entry.key)
        btnPopupFavorite.text = if (isFav) "Remover dos Favoritos" else "Adicionar aos Favoritos"
        btnPopupFavorite.setOnClickListener {
            favoritesStore.toggleFavorite(entry.key)
            popupOverlay.visibility = View.GONE
            refreshCurrentList()
        }

        btnPopupFolder.setOnClickListener {
            popupOverlay.visibility = View.GONE
            showMoveToFolderDialog(entry)
        }

        btnPopupAppInfo.setOnClickListener {
            popupOverlay.visibility = View.GONE
            repository.openAppInfo(entry)
        }

        btnPopupHide.setOnClickListener {
            prefsStore.hideApp(entry.key)
            popupOverlay.visibility = View.GONE
            applyHiddenFilterAndRefresh()
        }

        popupShortcutsContainer.removeAllViews()
        popupOverlay.visibility = View.VISIBLE

        popupShortcutsJob?.cancel()
        popupShortcutsJob = scope.launch {
            val shortcuts = repository.getAppShortcuts(entry)
            if (isFinishing || isDestroyed || popupOverlay.visibility != View.VISIBLE) return@launch
            val dp = resources.displayMetrics.density
            for (sc in shortcuts) {
                val tv = TextView(this@MainActivity).apply {
                    text = "↳ ${sc.shortLabel ?: sc.longLabel}"
                    textSize = 14f
                    setTextColor(getColor(R.color.on_surface_primary))
                    setPadding(0, (10 * dp).toInt(), 0, (10 * dp).toInt())
                    setOnClickListener {
                        popupOverlay.visibility = View.GONE
                        repository.startShortcut(sc)
                    }
                }
                popupShortcutsContainer.addView(tv)
            }
        }
    }

    private fun showMoveToFolderDialog(entry: AppEntry) {
        val folders = prefsStore.getFolders()
        val options = ArrayList<String>(folders.size + 1)
        for (f in folders) options.add(f.name)
        options.add("+ Nova Pasta...")

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Mover ${entry.label} para Pasta")
            .setItems(options.toTypedArray()) { _, which ->
                if (which < folders.size) {
                    prefsStore.addAppToFolder(folders[which].name, entry.key)
                    refreshCurrentList()
                } else {
                    val input = EditText(this).apply { hint = "Nome da pasta" }
                    AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setTitle("Nova Pasta")
                        .setView(input)
                        .setPositiveButton("Criar") { _, _ ->
                            val name = input.text?.toString()?.trim().orEmpty().ifEmpty { "Pasta" }
                            prefsStore.addAppToFolder(name, entry.key)
                            refreshCurrentList()
                        }
                        .setNegativeButton("Cancelar", null)
                        .show()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun showFolderPopup(folder: PrefsStore.PopupFolder) {
        tvFolderPopupTitle.text = folder.name
        folderAppsContainer.removeAllViews()
        val dp = resources.displayMetrics.density
        val appByKey = rawAllApps.associateBy { it.key }

        for (key in folder.appKeys) {
            val entry = appByKey[key] ?: continue
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, (8 * dp).toInt(), 0, (8 * dp).toInt())
            }
            val tv = TextView(this).apply {
                text = entry.label
                textSize = 15f
                setTextColor(getColor(R.color.on_surface_primary))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    folderPopupOverlay.visibility = View.GONE
                    launchApp(entry)
                }
            }
            val removeBtn = TextView(this).apply {
                text = "×"
                textSize = 17f
                setTextColor(getColor(R.color.on_surface_secondary))
                setPadding((10 * dp).toInt(), (4 * dp).toInt(), (6 * dp).toInt(), (4 * dp).toInt())
                setOnClickListener {
                    prefsStore.removeAppFromFolder(folder.id, key)
                    folderPopupOverlay.visibility = View.GONE
                    refreshCurrentList()
                }
            }
            row.addView(tv)
            row.addView(removeBtn)
            folderAppsContainer.addView(row)
        }
        folderPopupOverlay.visibility = View.VISIBLE
    }
}
