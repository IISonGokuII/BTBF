package com.btbf.app

import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.WebView
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowDialog
import java.time.Duration

/** Spielt Tastendrücke der Fernbedienung durch und prüft, was auf dem Schirm passiert. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class RemoteControlTest {

    private lateinit var activity: MainActivity

    @Before fun start() {
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
    }

    private fun view(id: Int): View = activity.findViewById(id)
    private fun visible(id: Int) = view(id).visibility == View.VISIBLE
    private val cursor get() = view(R.id.cursor) as CursorView
    private val web get() = (view(R.id.pageContainer) as android.view.ViewGroup).getChildAt(0) as WebView

    private fun down(code: Int) = activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
    private fun up(code: Int) = activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    private fun key(code: Int) { down(code); up(code); idle(50) }
    /** Lässt Zeit Bild für Bild vergehen; ein großer Sprung würde Zwischenbilder auslassen. */
    private fun idle(ms: Long) = repeat((ms / 16 + 1).toInt()) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16)) }

    private fun openPage() {
        Store(activity).startPage = "https://example.com"
        activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        assertFalse(visible(R.id.home))
        idle(50)
    }

    @Test fun startsOnHomeWithFocus() {
        assertTrue(visible(R.id.home))
        assertTrue(view(R.id.homeAddress).isFocused)
    }

    @Test fun arrowsShowAndMoveCursorWithoutActivation() {
        openPage()
        idle(6000)
        assertFalse("blendet sich aus", visible(R.id.cursor))
        val x = cursor.motion.x
        down(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(visible(R.id.cursor))
        idle(300)
        up(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(cursor.motion.x > x + 20)
        val stopped = cursor.motion.x
        idle(300)
        assertEquals(stopped, cursor.motion.x)
    }

    @Test fun menuAndInfoToggleBar() {
        openPage()
        for (code in listOf(KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_INFO)) {
            key(code)
            assertTrue(visible(R.id.bar))
            assertTrue(view(R.id.barHome).isFocused)
            key(code)
            assertFalse(visible(R.id.bar))
        }
    }

    @Test fun barReceivesOkAndClosesWithBackOrUp() {
        openPage()
        key(KeyEvent.KEYCODE_MENU)
        view(R.id.barLarger).requestFocus()
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        idle(100)
        assertEquals(110, Store(activity).zoom)
        assertTrue("Leiste bleibt beim Zoomen offen", visible(R.id.bar))
        key(KeyEvent.KEYCODE_BACK)
        assertFalse(visible(R.id.bar))
        assertFalse(visible(R.id.home))
        key(KeyEvent.KEYCODE_MENU)
        key(KeyEvent.KEYCODE_DPAD_UP)
        assertFalse(visible(R.id.bar))
    }

    @Test fun shortOkClicksAtCursorAndLongOkOpensMenu() {
        openPage()
        val touches = mutableListOf<Triple<Int, Float, Float>>()
        web.setOnTouchListener { _, e -> touches += Triple(e.actionMasked, e.x, e.y); false }

        key(KeyEvent.KEYCODE_DPAD_CENTER)
        idle(100)
        val (x, y) = cursor.motion.x to cursor.motion.y
        assertEquals(listOf(Triple(0, x, y), Triple(1, x, y)), touches)
        assertNull(ShadowDialog.getLatestDialog())

        touches.clear()
        down(KeyEvent.KEYCODE_DPAD_CENTER)
        idle(800)
        up(KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue((ShadowDialog.getLatestDialog() as AlertDialog).isShowing)
        assertFalse("langes Drücken klickt nicht", touches.any { it.first == 1 })
    }

    @Test fun backGoesHomeThenExits() {
        openPage()
        key(KeyEvent.KEYCODE_BACK)
        assertTrue(visible(R.id.home))
        key(KeyEvent.KEYCODE_BACK)
        assertTrue(activity.isFinishing)
    }

    @Test fun addressDialogOpensPage() {
        idle(50)
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        val input = dialog.currentFocus as EditText
        input.setText("example.com")
        input.onEditorAction(EditorInfo.IME_ACTION_GO)
        idle(50)
        assertFalse(dialog.isShowing)
        assertFalse(visible(R.id.home))
        assertEquals("https://example.com", shadowOf(web).lastLoadedUrl)
    }

    @Test fun favoritesPersist() {
        val store = Store(activity)
        store.addFavorite(Favorite("https://a.de", "A \"zitiert\""))
        store.addFavorite(Favorite("https://a.de", "A2"))
        assertEquals(listOf(Favorite("https://a.de", "A2")), Store(activity).favorites)
        store.removeFavorite("https://a.de")
        assertTrue(store.favorites.isEmpty())
    }
}
