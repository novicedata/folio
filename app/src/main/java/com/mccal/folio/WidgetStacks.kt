package com.mccal.folio

/**
 * iOS-style Smart Stacks. A widget placement shows its own widget first; [extras] are further widgets
 * stacked behind it in the same spot (swipe vertically between them). Pure logic, unit-tested.
 *
 * Safety: the widget host deletes any bound widget id that Home doesn't retain, so every stacked id
 * must stay in [retained] for as long as its placement (or the undoable previous layout) exists.
 */
internal object WidgetStacks {
    /** All cards of a stack in display order. */
    fun cards(primary: Int, extras: List<Int>?): List<Int> = (listOf(primary) + extras.orEmpty()).distinct()

    /** Bound widget ids held by stacks whose placement still exists in one of [slots]. */
    fun retained(stacks: Map<Int, List<Int>>, slots: Set<Int>): Set<Int> =
        stacks.filterKeys { it in slots }.values.flatten().filter { it >= 0 }.toSet()

    /** Drops stacks for placements that no longer exist and empty stacks. */
    fun prune(stacks: Map<Int, List<Int>>, slots: Set<Int>): Map<Int, List<Int>> =
        stacks.filter { (slot, extras) -> slot in slots && extras.isNotEmpty() }

    fun add(extras: List<Int>?, primary: Int, id: Int): List<Int> =
        if (id == primary || extras?.contains(id) == true) extras.orEmpty() else extras.orEmpty() + id

    /**
     * Removes [id] from a stack. Returns the new primary id and extras, or null when [id] isn't in the
     * stack or is its only card (remove the whole widget instead).
     */
    fun remove(primary: Int, extras: List<Int>, id: Int): Pair<Int, List<Int>>? = when {
        id != primary && id in extras -> primary to (extras - id)
        id == primary && extras.isNotEmpty() -> extras.first() to extras.drop(1)
        else -> null
    }

    /** Makes [id] the card shown first, keeping the others in their order after it. */
    fun showFirst(primary: Int, extras: List<Int>, id: Int): Pair<Int, List<Int>>? {
        val all = cards(primary, extras)
        if (id !in all || id == primary) return null
        val rest = all - id
        return id to rest
    }
}

/** Stacks and Smart Rotate for Home's widget drawing (provided by LauncherScreen). */
internal val LocalWidgetStacks = androidx.compose.runtime.compositionLocalOf { emptyMap<Int, List<Int>>() }
internal val LocalStackRotate = androidx.compose.runtime.compositionLocalOf { true }

/**
 * The span a size word saved by an older build stands for, in Home grid cells. A widget's size on
 * the Today View was one of three words once (SMALL, MEDIUM, LARGE), folded from whatever its
 * provider asked for; the page keeps the span itself now (27.b.8.11.6), and a saved word is read
 * as the span it always drew at, so a saved page stands exactly as it stood.
 */
internal fun legacyTodaySpan(name: String?): WidgetSpan? = when (name) {
    "SMALL" -> WidgetSpan(2, 2)
    "MEDIUM" -> WidgetSpan(4, 2)
    "LARGE" -> WidgetSpan(4, 4)
    else -> null
}

/** A saved Today span, as text: a legacy size word, or "width x height" in Home grid cells. */
internal fun parseTodaySpan(raw: String?): WidgetSpan? {
    if (raw == null) return null
    legacyTodaySpan(raw)?.let { return it }
    val parts = raw.split('x')
    if (parts.size != 2) return null
    val width = parts[0].toIntOrNull() ?: return null
    val height = parts[1].toIntOrNull() ?: return null
    return WidgetSpan(width.coerceIn(1, GRID_COLUMNS), height.coerceIn(1, GRID_ROWS))
}

/** The text [parseTodaySpan] reads back: a Today span in Home grid cells. */
internal fun todaySpanText(span: WidgetSpan) = "${span.width}x${span.height}"

/**
 * One widget on the Today View: a bound app widget id (>= 0) or a Folio built-in card id (< 0),
 * at the span it stands at, in Home grid cells — the span its provider asked for, or the one the
 * person gave it in the page's own size menu, never folded into a grade (27.b.8.11.6).
 */
data class TodayWidget(val id: Int, val span: WidgetSpan)

internal val DEFAULT_TODAY_WIDGETS = listOf(TodayWidget(CLOCK_WIDGET, WidgetSpan(2, 2)), TodayWidget(DATE_WIDGET, WidgetSpan(2, 2)))

/** Pure edits for the Today View's widget list. */
internal object TodayWidgets {
    fun add(list: List<TodayWidget>, widget: TodayWidget) = if (list.any { it.id == widget.id }) list else list + widget
    fun remove(list: List<TodayWidget>, id: Int) = list.filterNot { it.id == id }
    /** Moves a widget up (-1) or down (+1) one place. */
    fun move(list: List<TodayWidget>, id: Int, delta: Int): List<TodayWidget> {
        val from = list.indexOfFirst { it.id == id }
        val to = from + delta
        if (from < 0 || to !in list.indices) return list
        return list.toMutableList().apply { add(to, removeAt(from)) }
    }
    /** Moves a widget to [index] in the list, the order a drag leaves the page in. */
    fun moveTo(list: List<TodayWidget>, id: Int, index: Int): List<TodayWidget> {
        val from = list.indexOfFirst { it.id == id }
        if (from < 0) return list
        val to = index.coerceIn(0, list.lastIndex)
        if (to == from) return list
        return list.toMutableList().apply { add(to, removeAt(from)) }
    }
    /** Stands a widget at a new span, the size its menu chose. */
    fun resize(list: List<TodayWidget>, id: Int, span: WidgetSpan): List<TodayWidget> =
        list.map { if (it.id == id) it.copy(span = span) else it }
    fun retained(list: List<TodayWidget>): Set<Int> = list.map { it.id }.filter { it >= 0 }.toSet()
}
