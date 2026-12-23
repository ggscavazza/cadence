package dev.cadence.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

/**
 * The protocol library: what Huberman actually says, where he said it, and how
 * strong the evidence is.
 *
 * The one rule this file exists to protect: a claim is his, not the app's. Every
 * protocol keeps [hisClaim] separate from the evidence summary, and anything the
 * app changed from the source carries [deviationFromSource] so the screen can say
 * so instead of attributing the app's number to him.
 */
data class ProtocolSource(val episode: String, val timestamp: String, val url: String?)

data class Evidence(
    /** One of the library's own scale words: established, plausible, thin, opinion. */
    val tier: String,
    val summary: String,
    val source: ProtocolSource?
)

/** A second claim in the same line that is weaker than the first, kept apart on purpose. */
data class ClaimTier(val claim: String, val tier: String)

/** The short form the day screen shows, in the library's own words. */
data class AppCard(val title: String, val line: String, val why: String, val done: String)

data class Practice(
    /** wake, sleep, meal, clock or free. Null for a reference-only entry. */
    val anchor: String?,
    val windowMin: IntRange?,
    val durationMin: IntRange?,
    val durationByCondition: List<Pair<String, Int>>,
    val frequency: String?,
    val details: List<String>
) {
    /** True when the scheduler can place this one on a clock at all. */
    val schedulable: Boolean get() = anchor != null && windowMin != null
}

data class Protocol(
    val id: String,
    val name: String,
    val category: String,
    /** anchor, core, optional or reference_only. */
    val optionality: String,
    val oneLiner: String,
    val whatItIs: String,
    /** His words, always shown under his name. */
    val hisClaim: String,
    val claimTiers: List<ClaimTier>,
    val mechanism: String,
    val practice: Practice?,
    val evidence: Evidence,
    /** Set when the app's number is not his, and says so on screen. */
    val deviationFromSource: String?,
    /** False for reference-only entries, which are never scheduled and never prompted. */
    val scheduled: Boolean,
    val card: AppCard? = null
) {
    val isReferenceOnly: Boolean get() = optionality == "reference_only" || !scheduled
}

data class ProtocolLibrary(
    val version: String,
    val protocols: List<Protocol>,
    val evidenceScale: List<String>
) {
    fun byId(id: String): Protocol? = protocols.firstOrNull { it.id == id }

    /** Everything the scheduler is allowed to place on a day. */
    val schedulable: List<Protocol>
        get() = protocols.filter { it.scheduled && it.practice?.schedulable == true }
}

object Protocols {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(text: String): ProtocolLibrary {
        val root = runCatching { json.parseToJsonElement(text) }.getOrNull() as? JsonObject
            ?: return ProtocolLibrary("", emptyList(), emptyList())
        val protocols = (root["protocols"] as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.let(::record) }
            ?: emptyList()
        val scale = (root["evidence_scale"] as? JsonArray)
            ?.mapNotNull { element ->
                when (element) {
                    is JsonObject -> string(element, "id") ?: string(element, "tier")
                    is JsonPrimitive -> element.content
                    else -> null
                }
            }
            ?: emptyList()
        return ProtocolLibrary(
            version = string(root, "library_version") ?: "",
            protocols = protocols,
            evidenceScale = scale
        )
    }

    private fun record(o: JsonObject): Protocol? {
        val id = string(o, "id") ?: return null
        val practice = (o["practice"] as? JsonObject)?.let(::practice)
        val evidenceObject = o["evidence"] as? JsonObject
        val scheduled = (o["scheduled"] as? JsonPrimitive)?.booleanOrNull
            ?: (string(o, "optionality") != "reference_only")
        return Protocol(
            id = id,
            name = string(o, "name") ?: id,
            category = string(o, "category") ?: "",
            optionality = string(o, "optionality") ?: "core",
            oneLiner = string(o, "one_liner") ?: "",
            whatItIs = string(o, "what_it_is") ?: "",
            hisClaim = string(o, "his_claim") ?: "",
            claimTiers = claimTiers(o),
            mechanism = string(o, "mechanism") ?: "",
            practice = practice,
            evidence = Evidence(
                tier = evidenceObject?.let { string(it, "tier") } ?: "opinion",
                summary = evidenceObject?.let { string(it, "summary") } ?: "",
                source = source(o, evidenceObject)
            ),
            deviationFromSource = deviation(o),
            scheduled = scheduled,
            card = (o["app"] as? JsonObject)?.let { card ->
                AppCard(
                    title = string(card, "title") ?: "",
                    line = string(card, "line") ?: "",
                    why = string(card, "why") ?: "",
                    done = string(card, "done") ?: "Done"
                )
            }
        )
    }

    /** The field is either a note or an object that says whether it applies and why. */
    private fun deviation(o: JsonObject): String? {
        val raw = o["deviation_from_source"] ?: return null
        if (raw is JsonPrimitive) return raw.content.takeIf { it.isNotBlank() }
        val obj = raw as? JsonObject ?: return null
        if ((obj["applies"] as? JsonPrimitive)?.booleanOrNull == false) return null
        return string(obj, "note")
    }

    private fun claimTiers(o: JsonObject): List<ClaimTier> =
        ((o["claim_tiers"] ?: (o["evidence"] as? JsonObject)?.get("claim_tiers")) as? JsonArray)?.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val claim = string(obj, "claim") ?: return@mapNotNull null
            ClaimTier(claim, string(obj, "tier") ?: "opinion")
        } ?: emptyList()

    /** The source line: the episode or newsletter it came from, and where in it. */
    private fun source(o: JsonObject, evidence: JsonObject?): ProtocolSource? {
        val list = (o["sources"] as? JsonArray)?.mapNotNull { it as? JsonObject } ?: return null
        val first = list.firstOrNull { string(it, "kind") == "episode" } ?: list.firstOrNull() ?: return null
        val timestamps = (first["timestamps"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }
        return ProtocolSource(
            episode = string(first, "title") ?: "",
            timestamp = timestamps?.firstOrNull() ?: "",
            url = string(first, "url")
        )
    }

    private fun practice(o: JsonObject): Practice {
        val anchor = string(o, "anchor")
        val window = range(o, "window_min")
        val duration = range(o, "duration_min")
        val conditions = (o["duration_by_condition"] as? JsonArray)?.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val condition = string(obj, "condition") ?: return@mapNotNull null
            val minutes = (obj["minutes"] as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
            condition to minutes
        } ?: emptyList()
        val details = (o["details"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content } ?: emptyList()
        return Practice(
            anchor = anchor,
            windowMin = window,
            durationMin = duration,
            durationByCondition = conditions,
            frequency = string(o, "frequency"),
            details = details
        )
    }

    private fun range(o: JsonObject, key: String): IntRange? {
        val array = o[key] as? JsonArray ?: return null
        val values = array.mapNotNull { (it as? JsonPrimitive)?.intOrNull }
        if (values.size != 2) return null
        return values[0]..values[1]
    }

    private fun string(o: JsonObject, key: String): String? =
        (o[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }

    /** The library the app ships, read from its asset. */
    fun bundled(text: String): ProtocolLibrary = parse(text)
}
