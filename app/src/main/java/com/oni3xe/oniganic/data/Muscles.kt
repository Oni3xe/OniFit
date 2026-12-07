package com.oni3xe.oniganic.data

/** The six body-part groups on the body map. Order is top to bottom on the figure; Back is the rear-view button. */
enum class BodyGroup(val label: String) {
    SHOULDERS("Shoulders"),
    CHEST("Chest"),
    ARMS("Arms"),
    ABS("Abs"),
    LEGS("Legs"),
    BACK("Back");

    companion object {
        fun parse(name: String?): BodyGroup? = entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}

/** How muscle names are shown. Stored names never change; only the label does. */
enum class MuscleNaming(val label: String) { SCIENTIFIC("Scientific"), GYM("Gym Bro") }

/**
 * How detailed the muscle list is. [SIMPLE]: the big muscles only ([MuscleCatalog.simpleByGroup]).
 * [FULL]: the group-level muscles plus every granular one ([MuscleCatalog.fullByGroup]). Stored
 * names never change with the mode; only what is offered and how it rolls up does.
 */
enum class MuscleComplexity(val label: String) { SIMPLE("Simple"), FULL("Full") }

/**
 * Seed data for the `muscles` table: the main muscles of each group, in picker order. The stored
 * (canonical) name is the key everywhere (templates, sets, library); [gymNames] / [scientificNames]
 * are display labels only.
 */
object MuscleCatalog {
    val byGroup: Map<BodyGroup, List<String>> = linkedMapOf(
        BodyGroup.SHOULDERS to listOf("Front deltoid", "Side deltoid", "Rear deltoid"),
        BodyGroup.CHEST to listOf("Upper chest", "Mid chest", "Lower chest"),
        BodyGroup.ARMS to listOf("Biceps", "Triceps", "Forearms"),
        BodyGroup.ABS to listOf("Rectus abdominis", "Obliques"),
        BodyGroup.LEGS to listOf("Quadriceps", "Hamstrings", "Glutes", "Calves", "Adductors", "Abductors", "Hip flexors"),
        BodyGroup.BACK to listOf("Latissimus dorsi", "Trapezius", "Rhomboids", "Erector spinae"),
    )

    /**
     * Muscles merged or removed from the catalog, mapped to the muscle that now carries their work.
     * Stored data is rewritten on open (see OniDb) and backups are mapped on import; [canonical]
     * also resolves these, so any old name still reads as its replacement.
     */
    val retired: Map<String, String> = linkedMapOf(
        "Rotator cuff" to "Rear deltoid",
        "Pectoralis minor" to "Mid chest",
        "Brachialis" to "Biceps",
        "Brachioradialis" to "Forearms", "Forearm flexors" to "Forearms", "Forearm extensors" to "Forearms",
        "Transverse abdominis" to "Rectus abdominis", "Serratus anterior" to "Obliques",
        "Inner quads" to "Quadriceps", "Outer quads" to "Quadriceps",
        "Upper trapezius" to "Trapezius", "Mid trapezius" to "Trapezius", "Lower trapezius" to "Trapezius",
        "Teres major" to "Latissimus dorsi",
    )

    /** [muscle] with a retired name replaced by its merged muscle; other names unchanged. */
    fun migrate(muscle: String): String = retired.entries.firstOrNull { it.key.equals(muscle.trim(), ignoreCase = true) }?.value ?: muscle

    /** Nullable [migrate]. */
    fun migrateOrNull(muscle: String?): String? = muscle?.let(::migrate)

    /** Plain gym names (default UI). */
    val gymNames: Map<String, String> = mapOf(
        "Front deltoid" to "Front delts", "Side deltoid" to "Side delts", "Rear deltoid" to "Rear delts",
        "Chest" to "Chest", "Upper chest" to "Upper chest", "Mid chest" to "Mid chest", "Lower chest" to "Lower chest",
        "Biceps" to "Biceps", "Triceps" to "Triceps", "Forearms" to "Forearms",
        "Rectus abdominis" to "Abs", "Obliques" to "Obliques",
        "Quadriceps" to "Quads", "Hamstrings" to "Hamstrings",
        "Glutes" to "Glutes", "Calves" to "Calves", "Adductors" to "Inner thighs", "Abductors" to "Outer hips", "Hip flexors" to "Hip flexors",
        "Latissimus dorsi" to "Lats", "Trapezius" to "Traps", "Rhomboids" to "Upper back", "Erector spinae" to "Lower back",
    )

    /** Anatomical names (optional setting). */
    val scientificNames: Map<String, String> = mapOf(
        "Front deltoid" to "Anterior deltoid", "Side deltoid" to "Lateral deltoid", "Rear deltoid" to "Posterior deltoid",
        "Chest" to "Pectoralis major", "Upper chest" to "Pectoralis major (clavicular)", "Mid chest" to "Pectoralis major (sternal)",
        "Lower chest" to "Pectoralis major (abdominal)", "Biceps" to "Biceps brachii",
        "Triceps" to "Triceps brachii", "Forearms" to "Forearm flexors & extensors", "Rectus abdominis" to "Rectus abdominis",
        "Obliques" to "External obliques", "Quadriceps" to "Quadriceps femoris",
        "Hamstrings" to "Biceps femoris", "Glutes" to "Gluteus maximus", "Calves" to "Gastrocnemius", "Adductors" to "Adductor magnus",
        "Abductors" to "Gluteus medius", "Hip flexors" to "Iliopsoas", "Latissimus dorsi" to "Latissimus dorsi",
        "Trapezius" to "Trapezius", "Rhomboids" to "Rhomboids", "Erector spinae" to "Erector spinae",
    )

    /** Group-level muscles that stand for several granular ones (a set on one trains all of them). */
    val umbrella: Map<String, List<String>> = linkedMapOf("Chest" to listOf("Upper chest", "Mid chest", "Lower chest"))
    private val umbrellaGroup: Map<String, BodyGroup> = mapOf("Chest" to BodyGroup.CHEST)

    /** The Simple list (picker order). Each is an umbrella or a granular muscle that stays as is. */
    val simpleByGroup: Map<BodyGroup, List<String>> = linkedMapOf(
        BodyGroup.SHOULDERS to listOf("Front deltoid", "Rear deltoid"),
        BodyGroup.CHEST to listOf("Chest"),
        BodyGroup.ARMS to listOf("Biceps", "Triceps"),
        BodyGroup.ABS to listOf("Rectus abdominis", "Obliques"),
        BodyGroup.LEGS to listOf("Quadriceps", "Hamstrings", "Abductors", "Adductors"),
        BodyGroup.BACK to listOf("Trapezius", "Latissimus dorsi", "Erector spinae"),
    )

    /**
     * Granular muscle -> the Simple muscle it rolls up into. Muscles in [simpleByGroup] map to
     * themselves; Calves and Forearms have no parent and are left out of Simple views.
     */
    private val simpleParent: Map<String, String> = linkedMapOf(
        "Upper chest" to "Chest", "Mid chest" to "Chest", "Lower chest" to "Chest",
        "Side deltoid" to "Front deltoid", "Glutes" to "Hamstrings", "Hip flexors" to "Quadriceps", "Rhomboids" to "Trapezius",
    )

    /** Full list (picker order): the umbrella first, then the granular muscles of each group. */
    val fullByGroup: Map<BodyGroup, List<String>> =
        byGroup.mapValues { (g, names) -> umbrellaGroup.filterValues { it == g }.keys.toList() + names }

    /** What the creator offers for [c]. */
    fun pickerFor(c: MuscleComplexity): Map<BodyGroup, List<String>> = if (c == MuscleComplexity.SIMPLE) simpleByGroup else fullByGroup

    /** Granular muscles a set on [muscle] trains: an umbrella's children, else the muscle itself (canonical when known). */
    fun expand(muscle: String): List<String> {
        val c = canonical(muscle) ?: return listOf(muscle.trim())
        return umbrella[c] ?: listOf(c)
    }

    /**
     * The Simple muscle [muscle] rolls up into, or null when it has none (Calves, Forearms).
     * Names outside the catalog (user muscles) pass through unchanged.
     */
    fun simpleOf(muscle: String): String? {
        val c = canonical(muscle) ?: return muscle.trim()
        if (simpleByGroup.values.any { c in it }) return c
        return simpleParent[c]
    }

    /** How a muscle shows in [c]: Simple rolls up ([simpleOf]); Full keeps the canonical name. */
    fun viewOf(muscle: String, c: MuscleComplexity): String? =
        if (c == MuscleComplexity.SIMPLE) simpleOf(muscle) else canonical(muscle) ?: muscle.trim()

    /** Display label of a stored muscle name; unknown (user) names pass through. */
    fun label(muscle: String, naming: MuscleNaming): String {
        val key = canonical(muscle) ?: return muscle
        return (if (naming == MuscleNaming.GYM) gymNames[key] else scientificNames[key]) ?: key
    }

    /** Catalog spelling of [muscle] (case-insensitive), or null when it is not in the catalog. */
    fun canonical(muscle: String?): String? = muscle?.let { m -> migrate(m).let { n -> known.firstOrNull { it.equals(n.trim(), ignoreCase = true) } } }

    private val known: List<String> by lazy { byGroup.values.flatten() + umbrella.keys }

    val all: List<Muscle> = byGroup.flatMap { (g, names) -> names.mapIndexed { i, n -> Muscle(n, g.name, i) } }

    /** Group of a muscle name, or null when it is not in the catalog. */
    fun groupOf(muscle: String?): BodyGroup? =
        canonical(muscle)?.let { m -> umbrellaGroup[m] ?: byGroup.entries.firstOrNull { (_, names) -> m in names }?.key }
}
