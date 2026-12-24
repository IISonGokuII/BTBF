package com.btbf.app

import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.GridLayoutManager
import com.btbf.app.databinding.ActivityMainBinding

/**
 * Drei Zustände: Startbildschirm, Seite mit Zeiger, Seite mit offener Leiste.
 *
 * Alle Tasten laufen über [dispatchKeyEvent], also bevor der WebView sie sieht.
 * In onKeyDown kämen nur die Tasten an, die der WebView nicht selbst verbraucht.
 */
class MainActivity : AppCompatActivity(), Browser.Events {

    private lateinit var ui: ActivityMainBinding
    private lateinit var store: Store
    private lateinit var browser: Browser
    private lateinit var favorites: FavoritesAdapter

    private val handler = Handler(Looper.getMainLooper())
    private var fullscreenView: View? = null
    private var okDown = false
    private var backDown = false
    private val okLongPress = Runnable {
        okDown = false
        openContextMenu()
    }

    /** Nur für Handys und Tablets. Manche TV-Geräte melden fälschlich einen Touchscreen. */
    private val needsTouchMenu by lazy {
        packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) &&
            !packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) &&
            !packageManager.hasSystemFeature("amazon.hardware.fire_tv")
    }

    private val onHome get() = ui.home.isVisible
    private val barOpen get() = ui.bar.isVisible

    // ---------------------------------------------------------------- Aufbau

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ui = ActivityMainBinding.inflate(layoutInflater)
        setContentView(ui.root)
        WindowCompat.getInsetsController(window, ui.root).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        store = Store(this)
        createBrowser()

        ui.cursor.motion.speedFactor = SPEEDS[store.cursorSpeed]
        ui.cursor.onEdgeScroll = { dx, dy ->
            PointerInput.scroll(pageTarget(), ui.cursor.motion.x, ui.cursor.motion.y, dx, dy)
        }

        favorites = FavoritesAdapter(onOpen = { open(it.url) }, onLongPress = ::askRemoveFavorite)
        val columns = (resources.configuration.screenWidthDp / 240).coerceIn(1, 4)
        ui.homeFavorites.layoutManager = GridLayoutManager(this, columns)
        ui.homeFavorites.adapter = favorites
        ui.homeAddress.setOnClickListener { askAddress() }

        setupBar()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goBack()
        })

        showHome()
        store.startPage?.let(::open)
    }

    private fun createBrowser() {
        browser = Browser(this, store, this)
        ui.pageContainer.addView(browser.view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    private fun setupBar() {
        fun action(view: View, keepOpen: Boolean = false, run: () -> Unit) = view.setOnClickListener {
            if (!keepOpen) hideBar()
            run()
        }
        action(ui.barHome) { showHome() }
        action(ui.barBack) { if (browser.view.canGoBack()) browser.view.goBack() else showHome() }
        action(ui.barForward) { browser.view.goForward() }
        action(ui.barReload) { browser.view.reload() }
        action(ui.barAddress) { askAddress() }
        action(ui.barFavorite) { toggleFavorite() }
        action(ui.barSmaller, keepOpen = true) { setZoom(Zoom.smaller(store.zoom)) }
        action(ui.barLarger, keepOpen = true) { setZoom(Zoom.larger(store.zoom)) }
        action(ui.barSettings) { openSettings() }
        ui.touchMenu.setOnClickListener { toggleBar() }
    }

    override fun onResume() {
        super.onResume()
        if (!onHome) browser.view.onResume()
    }

    override fun onPause() {
        browser.view.onPause()
        CookieManager.getInstance().flush()
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        ui.pageContainer.removeAllViews()
        browser.view.destroy()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Öffnet sich ein Dialog, bekommt dieser das Loslassen der Taste, nicht wir.
        if (!hasFocus) {
            ui.cursor.stop()
            cancelOk()
        }
    }

    // ---------------------------------------------------------------- Fernbedienung

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Bildschirmtastatur: gehört dem Textfeld.
        if (event.flags and KeyEvent.FLAG_SOFT_KEYBOARD != 0) return super.dispatchKeyEvent(event)

        val pressed = event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0
        when (event.keyCode) {
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_INFO -> {
                if (pressed) if (onHome) openSettings() else toggleBar()
                return true
            }
            KeyEvent.KEYCODE_BACK -> {
                if (pressed) backDown = true
                if (event.action == KeyEvent.ACTION_UP && backDown) {
                    backDown = false
                    if (!event.isCanceled) onBackPressedDispatcher.onBackPressed()
                }
                return true
            }
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                if (pressed && !onHome) browser.togglePlayback()
                return true
            }
        }

        // Startbildschirm und Leiste nutzen die normale Fokus-Steuerung von Android.
        if (onHome) return super.dispatchKeyEvent(event)
        if (barOpen) {
            if (event.keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                if (pressed) hideBar()
                return true
            }
            return super.dispatchKeyEvent(event)
        }

        return when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> moveCursor(event, -1, 0)
            KeyEvent.KEYCODE_DPAD_RIGHT -> moveCursor(event, 1, 0)
            KeyEvent.KEYCODE_DPAD_UP -> moveCursor(event, 0, -1)
            KeyEvent.KEYCODE_DPAD_DOWN -> moveCursor(event, 0, 1)
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> handleOk(event)
            else -> super.dispatchKeyEvent(event)
        }
    }

    private fun moveCursor(event: KeyEvent, dx: Int, dy: Int): Boolean {
        when {
            event.action == KeyEvent.ACTION_UP -> ui.cursor.release(dx, dy)
            event.repeatCount == 0 -> ui.cursor.press(dx, dy)
        }
        return true
    }

    private fun handleOk(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            okDown = true
            ui.cursor.show()
            handler.postDelayed(okLongPress, LONG_PRESS_MS)
        } else if (event.action == KeyEvent.ACTION_UP && okDown) {
            cancelOk()
            PointerInput.click(pageTarget(), ui.cursor.motion.x, ui.cursor.motion.y)
        }
        return true
    }

    private fun cancelOk() {
        okDown = false
        handler.removeCallbacks(okLongPress)
    }

    private fun goBack() {
        when {
            barOpen -> hideBar()
            fullscreenView != null -> browser.exitFullscreen()
            onHome -> finish()
            browser.view.canGoBack() -> browser.view.goBack()
            else -> showHome()
        }
    }

    /** Ansicht, die Klicks bekommt: das Vollbildvideo oder die Seite. */
    private fun pageTarget(): View = fullscreenView ?: browser.view

    // ---------------------------------------------------------------- Zustände

    private fun showHome() {
        hideBar()
        if (fullscreenView != null) browser.exitFullscreen()
        ui.cursor.hideNow()
        browser.view.onPause()
        ui.pageContainer.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        ui.touchMenu.isVisible = false
        ui.progress.isVisible = false
        ui.home.isVisible = true
        refreshFavorites()
        ui.homeAddress.requestFocus()
    }

    private fun refreshFavorites() {
        favorites.items = store.favorites
        ui.homeEmpty.isVisible = favorites.items.isEmpty()
        // Eine leere Liste würde sonst unsichtbar den Fokus übernehmen.
        ui.homeFavorites.isFocusable = favorites.items.isNotEmpty()
    }

    private fun open(url: String) {
        browser.view.onResume()
        browser.load(url)
        ui.home.isVisible = false
        ui.touchMenu.isVisible = needsTouchMenu
        focusPage()
        ui.cursor.show()
    }

    private fun focusPage() {
        ui.pageContainer.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        pageTarget().requestFocus()
    }

    private fun toggleBar() = if (barOpen) hideBar() else showBar()

    private fun showBar() {
        ui.cursor.hideNow()
        cancelOk()
        // Sonst wandert der Fokus am Rand der Leiste in die Seite.
        ui.pageContainer.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        ui.bar.isVisible = true
        ui.bar.bringToFront()
        ui.barHome.requestFocus()
    }

    private fun hideBar() {
        if (!barOpen) return
        ui.bar.isVisible = false
        focusPage()
        ui.cursor.show()
    }

    // ---------------------------------------------------------------- Aktionen und Dialoge

    private fun setZoom(percent: Int) {
        store.zoom = percent
        browser.applyZoom()
        toast(getString(R.string.msg_zoom, percent))
    }

    private fun toggleFavorite() {
        val url = browser.url ?: return
        if (store.isFavorite(url)) {
            store.removeFavorite(url)
            toast(getString(R.string.msg_removed))
        } else {
            saveFavorite(Favorite(url, browser.title))
        }
    }

    private fun saveFavorite(favorite: Favorite) {
        store.addFavorite(favorite)
        toast(getString(R.string.msg_saved))
    }

    private fun askRemoveFavorite(favorite: Favorite) {
        AlertDialog.Builder(this)
            .setTitle(favorite.title)
            .setPositiveButton(R.string.remove) { _, _ ->
                store.removeFavorite(favorite.url)
                refreshFavorites()
                ui.homeAddress.requestFocus()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun askAddress() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_GO
            if (!onHome) setText(browser.url)
            selectAll()
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.address_title)
            .setView(input)
            .setPositiveButton(R.string.open) { _, _ -> Address.toUrl(input.text.toString())?.let(::open) }
            .setNegativeButton(R.string.cancel, null)
            .create()
        input.setOnEditorActionListener { _, _, _ ->
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            true
        }
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        dialog.show()
        input.requestFocus()
    }

    private fun openContextMenu() {
        if (fullscreenView != null) return showBar()
        PointerInput.probe(browser.view, ui.cursor.motion.x, ui.cursor.motion.y) {
            if (isFinishing || onHome) return@probe
            val hit = browser.view.hitTestResult
            if (hit.type != WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) {
                showContextMenu(hit.extra.takeIf { hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE })
            } else {
                // Bei verlinkten Bildern enthält extra nur die Bildadresse, der Link kommt hierüber.
                val message = Handler(Looper.getMainLooper()) { m ->
                    showContextMenu(m.data.getString("url"))
                    true
                }.obtainMessage()
                browser.view.requestFocusNodeHref(message)
            }
        }
    }

    private fun showContextMenu(link: String?) {
        if (isFinishing) return
        val items = mutableListOf<Pair<Int, () -> Unit>>()
        if (link != null && link.startsWith("http")) {
            items += R.string.ctx_open_link to { open(link) }
            items += R.string.ctx_save_link to { saveFavorite(Favorite(link, link)) }
        }
        browser.url?.let {
            items += (if (store.isFavorite(it)) R.string.ctx_unsave_page else R.string.ctx_save_page) to ::toggleFavorite
        }
        items += R.string.ctx_bar to ::showBar
        AlertDialog.Builder(this)
            .setTitle(link ?: getString(R.string.ctx_title))
            .setItems(items.map { getString(it.first) }.toTypedArray()) { _, i -> items[i].second() }
            .show()
    }

    private fun openSettings() {
        fun state(label: Int, on: Boolean) = getString(if (on) R.string.state_on else R.string.state_off, getString(label))
        val speed = getString(listOf(R.string.speed_slow, R.string.speed_normal, R.string.speed_fast)[store.cursorSpeed])

        val items = mutableListOf<Pair<String, () -> Unit>>()
        items += state(R.string.set_popups, store.blockPopups) to { store.blockPopups = !store.blockPopups; openSettings() }
        items += state(R.string.set_ads, store.blockAds) to {
            store.blockAds = !store.blockAds
            browser.settingsChanged()
            openSettings()
        }
        items += getString(R.string.set_speed, speed) to {
            store.cursorSpeed = (store.cursorSpeed + 1) % SPEEDS.size
            ui.cursor.motion.speedFactor = SPEEDS[store.cursorSpeed]
            openSettings()
        }
        val url = browser.url
        if (!onHome && url != null) items += getString(R.string.set_startpage) to {
            store.startPage = url
            toast(getString(R.string.msg_startpage))
        }
        if (store.startPage != null) items += getString(R.string.set_startpage_clear) to {
            store.startPage = null
            toast(getString(R.string.msg_startpage))
        }
        items += getString(R.string.set_clear) to ::askClearData
        items += getString(R.string.set_help) to ::showHelp

        AlertDialog.Builder(this)
            .setTitle(R.string.bar_settings)
            .setItems(items.map { it.first }.toTypedArray()) { _, i -> items[i].second() }
            .setNegativeButton(R.string.close, null)
            .show()
    }

    private fun askClearData() {
        AlertDialog.Builder(this)
            .setMessage(R.string.clear_question)
            .setPositiveButton(R.string.delete) { _, _ ->
                browser.view.clearHistory()
                browser.view.clearCache(true)
                CookieManager.getInstance().removeAllCookies(null)
                WebStorage.getInstance().deleteAllData()
                toast(getString(R.string.msg_cleared))
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showHelp() {
        AlertDialog.Builder(this)
            .setTitle(R.string.set_help)
            .setMessage(R.string.help_text)
            .setPositiveButton(R.string.close, null)
            .show()
    }

    private var lastToast: Toast? = null

    private fun toast(text: String) {
        lastToast?.cancel()
        lastToast = Toast.makeText(this, text, Toast.LENGTH_SHORT).also { it.show() }
    }

    // ---------------------------------------------------------------- Ereignisse des Browsers

    override fun onProgress(percent: Int) {
        ui.progress.progress = percent
        ui.progress.isVisible = percent < 100 && !onHome
    }

    override fun onPopupBlocked() = toast(getString(R.string.msg_popup))

    override fun onEnterFullscreen(view: View) {
        fullscreenView = view
        ui.fullscreenContainer.addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        ui.fullscreenContainer.isVisible = true
        ui.touchMenu.isVisible = false
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onExitFullscreen() {
        fullscreenView = null
        ui.fullscreenContainer.removeAllViews()
        ui.fullscreenContainer.isVisible = false
        ui.touchMenu.isVisible = !onHome && needsTouchMenu
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (!onHome && !barOpen) focusPage()
    }

    override fun onCrashed() {
        if (fullscreenView != null) onExitFullscreen()
        ui.pageContainer.removeAllViews()
        browser.view.destroy()
        createBrowser()
        showHome()
        toast(getString(R.string.msg_crashed))
    }

    private companion object {
        const val LONG_PRESS_MS = 500L
        val SPEEDS = floatArrayOf(0.6f, 1f, 1.6f)
    }
}
