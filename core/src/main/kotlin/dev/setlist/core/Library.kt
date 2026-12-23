package dev.setlist.core

/**
 * The library as the app browses it: search, and filters for what he has and
 * what he wants to train.
 *
 * Search has to work for a person, not for a database: nobody types "3/4
 * sit-up", they type "sit up", "abs" or "core". So the query is matched against
 * the name, and a small alias table expands the words people actually use.
 */
class LibraryIndex(val all: List<Exercise>) {

    private val aliases: Map<String, List<String>> = mapOf(
        "abs" to listOf("crunch", "sit-up", "core", "plank"),
        "core" to listOf("plank", "crunch", "sit-up", "hollow"),
        "pushup" to listOf("push-up", "push up"),
        "pullup" to listOf("pull-up", "pull up", "chin"),
        "chinup" to listOf("chin-up", "chin up"),
        "squat" to listOf("squat"),
        "rdl" to listOf("romanian deadlift", "stiff leg"),
        "ohp" to listOf("shoulder press", "overhead press", "military"),
        "bp" to listOf("bench press"),
        "dip" to listOf("dip"),
        "row" to listOf("row"),
        "glutes" to listOf("glute", "hip thrust", "bridge"),
        "hams" to listOf("hamstring", "leg curl", "romanian"),
        "calves" to listOf("calf"),
        "lats" to listOf("lat", "pulldown", "pull-up"),
        "delts" to listOf("shoulder", "lateral raise", "press"),
        "run" to listOf("run", "jog", "treadmill"),
        "stretch" to listOf("stretch", "mobility"),
        "warmup" to listOf("mobility", "stretch", "circle"),
        "arms" to listOf("curl", "triceps", "bicep")
    )

    fun search(
        query: String,
        category: Category? = null,
        equipment: Set<String> = emptySet(),
        patterns: Set<Pattern> = emptySet()
    ): List<Exercise> {
        val terms = expand(query)
        return all
            .asSequence()
            .filter { exercise ->
                (category == null || exercise.category == category) &&
                    (equipment.isEmpty() || exercise.equipment.all { it in equipment }) &&
                    (patterns.isEmpty() || exercise.patterns.any { it in patterns })
            }
            .map { exercise -> exercise to score(exercise, terms) }
            .filter { (_, score) -> terms.isEmpty() || score > 0 }
            .sortedWith(
                compareByDescending<Pair<Exercise, Int>> { it.second }
                    .thenBy { it.first.name }
            )
            .map { it.first }
            .toList()
    }

    /** Query words plus the words they usually mean. */
    private fun expand(query: String): List<String> {
        val words = query.lowercase().trim().split(" ", "/", ",", "-")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val expanded = words.toMutableList()
        words.forEach { word -> aliases[word]?.let { expanded += it } }
        return expanded.distinct()
    }

    private fun score(exercise: Exercise, terms: List<String>): Int {
        if (terms.isEmpty()) return 1
        val name = exercise.name.lowercase()
        var best = 0
        terms.forEach { term ->
            val hit = when {
                name == term -> 100
                name.startsWith(term) -> 60
                name.contains(" $term") -> 40
                name.contains(term) -> 25
                exercise.primary.any { it.name.lowercase().contains(term) } -> 12
                exercise.patterns.any { it.name.lowercase().contains(term) } -> 8
                exercise.equipment.any { it.lowercase().contains(term) } -> 5
                else -> 0
            }
            if (hit > best) best = hit
        }
        return best
    }

    /** Everything he can do with the kit he has. */
    fun available(equipment: Set<String>): List<Exercise> =
        all.filter { equipment.containsAll(it.equipment) }

    fun bySlug(slug: String): Exercise? = all.firstOrNull { it.slug == slug }

    /** The equipment strings actually used by the library, in the order the UI shows them. */
    fun equipmentInUse(): List<String> {
        val present = all.flatMap { it.equipment }.toSet()
        return Equipment.all.filter { it in present }
    }
}
