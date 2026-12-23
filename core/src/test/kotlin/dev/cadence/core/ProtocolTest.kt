package dev.cadence.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The protocol library is the app's honesty layer: every entry has to carry what
 * he said, how strong the evidence is, and where it came from. These tests fail
 * if a record arrives without them.
 */
class ProtocolTest {

    private val library = Protocols.parse(File("../protocols/protocols.json").readText())

    @Test
    fun `the shipped library parses`() {
        assertTrue(library.protocols.size >= 20, "expected the full library, got ${library.protocols.size}")
        assertTrue(library.evidenceScale.isNotEmpty(), "no evidence scale")
        assertEquals(library.protocols.size, library.protocols.map { it.id }.distinct().size)
    }

    @Test
    fun `every protocol says what he claims and how strong it is`() {
        library.protocols.forEach { protocol ->
            assertTrue(protocol.hisClaim.isNotBlank(), "${protocol.id} has no claim")
            assertTrue(protocol.oneLiner.isNotBlank(), "${protocol.id} has no one-liner")
            assertTrue(
                protocol.evidence.tier in library.evidenceScale,
                "${protocol.id} has tier ${protocol.evidence.tier}, which is not on the scale"
            )
            assertTrue(protocol.evidence.summary.isNotBlank(), "${protocol.id} has no evidence summary")
        }
    }

    @Test
    fun `a claim that carries two strengths keeps them apart`() {
        val split = library.protocols.filter { it.claimTiers.isNotEmpty() }
        assertTrue(split.isNotEmpty(), "no protocol kept its weaker claim separate")
        split.forEach { protocol ->
            protocol.claimTiers.forEach { tier ->
                assertTrue(tier.claim.isNotBlank())
                assertTrue(tier.tier in library.evidenceScale, "${protocol.id}: ${tier.tier} is off the scale")
            }
        }
    }

    @Test
    fun `the app's own numbers are marked as the app's`() {
        val deviating = library.protocols.filter { it.deviationFromSource != null }
        assertTrue(deviating.isNotEmpty(), "nothing records where the app departed from the source")
        deviating.forEach { assertTrue(it.deviationFromSource!!.isNotBlank()) }
    }

    @Test
    fun `a reference-only entry is never scheduled`() {
        val reference = library.protocols.filter { it.isReferenceOnly }
        reference.forEach { protocol ->
            assertTrue(
                protocol.practice?.windowMin == null,
                "${protocol.id} is reference-only but carries a window"
            )
        }
        assertTrue(library.schedulable.none { it.isReferenceOnly })
    }

    @Test
    fun `every schedulable protocol has an anchor and a window`() {
        library.schedulable.forEach { protocol ->
            val practice = protocol.practice
            assertTrue(practice != null && practice.anchor != null, "${protocol.id} has no anchor")
            assertTrue(practice!!.windowMin != null, "${protocol.id} has no window")
        }
    }

    @Test
    fun `the morning anchors the day`() {
        val light = library.byId("light.morning")
        assertTrue(light != null, "the morning light protocol is missing")
        assertEquals("wake", light!!.practice?.anchor)
        assertEquals(0, light.practice?.windowMin?.first)
        assertTrue(library.byId("caffeine.cutoff")?.practice?.anchor == "sleep")
        assertTrue(library.byId("light.evening-dim")?.practice?.anchor == "sleep")
    }
}
