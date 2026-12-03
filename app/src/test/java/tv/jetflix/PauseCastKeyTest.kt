package tv.jetflix

import org.junit.Assert.assertEquals
import org.junit.Test
import tv.jetflix.app.data.BaseItemPerson
import tv.jetflix.app.data.pauseCastKey

/** The pause cast row keys every card; two cards carrying the same raw name must never collide. */
class PauseCastKeyTest {
    @Test
    fun sameNameDifferentCharacterGetsUniqueKeys() {
        val local = BaseItemPerson(Name = "Jane Doe", Id = null, Role = "Herself", Type = "Actor")
        val guest = BaseItemPerson(Name = "Jane Doe", Id = null, Role = null, Type = "Actor")
        val keys = listOf(local, guest).mapIndexed { i, p -> pauseCastKey(i, p) }
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun blankNamesGetUniqueKeys() {
        val a = BaseItemPerson(Name = null, Id = null, Role = null, Type = "Actor")
        val b = BaseItemPerson(Name = null, Id = null, Role = null, Type = "GuestStar")
        val keys = listOf(a, b).mapIndexed { i, p -> pauseCastKey(i, p) }
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun jellyfinIdsStayKeyAnchors() {
        val p = BaseItemPerson(Name = "Jane Doe", Id = "abc123", Role = "Host", Type = "Actor")
        assertEquals("abc123#0", pauseCastKey(0, p))
    }
}
