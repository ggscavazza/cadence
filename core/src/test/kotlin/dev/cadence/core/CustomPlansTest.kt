package dev.cadence.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CustomPlansTest {

    @Test
    fun `thousand new plans receive distinct ids`() {
        val ids = (1..1000).map { CustomPlans.newPlan("Plan $it").id }.toSet()
        assertEquals(1000, ids.size)
        assertTrue(ids.all { it.startsWith("plan-") })
    }

    @Test
    fun `newPlan uses custom id supplier when provided`() {
        var next = 0
        val supplier = { "custom-${++next}" }
        val first = CustomPlans.newPlan("First", newId = supplier)
        val second = CustomPlans.newPlan("Second", newId = supplier)
        assertEquals("custom-1", first.id)
        assertEquals("custom-2", second.id)
    }

    @Test
    fun `legacy nanoTime ids still decode unchanged`() {
        val encoded = """[{"id":"plan-1a2b3c","name":"Legacy","days":[]}]"""
        val decoded = CustomPlans.decode(encoded)
        assertEquals(1, decoded.size)
        assertEquals("plan-1a2b3c", decoded.single().id)
        assertEquals("Legacy", decoded.single().name)
    }
}
