package tv.jetflix

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import tv.jetflix.app.ui.player.PauseEffects

/** The per-view effect signature decides when a recomposition may skip re-applying a RenderEffect. */
class PauseEffectsSignatureTest {
    private val off = PauseEffects.State(textureSurface = false, grayscale = false, blurRadius = 0f)
    private val gray = PauseEffects.State(textureSurface = true, grayscale = true, blurRadius = 0f)

    @Test
    fun sameStateSameSignature() {
        assertEquals(PauseEffects.signature(true, gray), PauseEffects.signature(true, gray))
    }

    @Test
    fun pauseFlipChangesSignature() {
        assertNotEquals(PauseEffects.signature(true, gray), PauseEffects.signature(false, gray))
    }

    @Test
    fun effectChangeChangesSignature() {
        assertNotEquals(PauseEffects.signature(true, off), PauseEffects.signature(true, gray))
    }
}
