package com.novicedata.twin

import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

private const val FOLDER_PREFIX = "folder:"

data class FolderEntry(val id: String, val title: String, val appIds: List<String>, val emptySlots: List<Int> = emptyList()) {
    internal fun slots(): List<String?> {
        if (emptySlots.isEmpty()) return appIds
        val gaps = emptySlots.toHashSet()
        val apps = appIds.iterator()
        return List(appIds.size + gaps.size) { index -> if (index in gaps) null else apps.next() }
    }

    internal fun withSlots(slots: List<String?>): FolderEntry {
        val kept = slots.dropLastWhile { it == null }
        return copy(appIds = kept.filterNotNull(), emptySlots = kept.indices.filter { kept[it] == null })
    }
}

internal fun FolderEntry.toFolderJson() = JSONObject().put("id", id).put("title", title)
    .put("apps", JSONArray(appIds)).apply { if (emptySlots.isNotEmpty()) put("emptySlots", JSONArray(emptySlots)) }

internal fun readFolderJson(json: JSONObject): FolderEntry {
    val apps = json.getJSONArray("apps")
    val gaps = json.optJSONArray("emptySlots")?.let { a -> List(a.length()) { a.getInt(it) } }.orEmpty()
    require(gaps.distinct().size == gaps.size && gaps.all { it in 0 until apps.length() + gaps.size - 1 })
    return FolderEntry(json.getString("id"), json.getString("title"), List(apps.length()) { apps.getString(it) }, gaps)
}

fun newFolderId(): String = FOLDER_PREFIX + UUID.randomUUID()
fun isReservedFolderId(id: String) = id.startsWith(FOLDER_PREFIX)
fun isFolderId(id: String) = id.startsWith(FOLDER_PREFIX) &&
    runCatching { UUID.fromString(id.removePrefix(FOLDER_PREFIX)) }.isSuccess

private fun HomeLayout.withoutShortcut(id: String) = copy(
    slots = slots.map { it?.takeUnless(id::equals) }.dropLastWhile { it == null },
    leadingSlots = leadingSlots.map { it?.takeUnless(id::equals) },
    dock = dock.map { it?.takeUnless(id::equals) },
)

fun createFolder(
    layout: HomeLayout,
    folder: FolderEntry,
    firstAppId: String,
    secondAppId: String,
    targetIndex: Int,
): HomeLayout {
    if (!isFolderId(folder.id) || layout.indexOfShortcut(folder.id) != null || layout.folder(folder.id) != null ||
        folder.title.isBlank() || firstAppId == secondAppId || listOf(firstAppId, secondAppId).any { it.isBlank() || isReservedFolderId(it) } ||
        layout.folders.any { existing -> firstAppId in existing.appIds || secondAppId in existing.appIds } ||
        homeCellPage(targetIndex) !in -1..layout.pageCount || targetIndex in widgetCellsForFolders(layout)) return layout
    val target = layout.slotAt(targetIndex)
    if (target != null && target != firstAppId && target != secondAppId) return layout
    var next = layout.withoutShortcut(firstAppId).withoutShortcut(secondAppId)
    next = next.withSlot(targetIndex, folder.id)
    return next.copy(
        folders = next.folders + folder.copy(appIds = listOf(firstAppId, secondAppId), emptySlots = emptyList()))
}

/**
 * Where Create Folder puts a new folder: the first free cell on [preferredPage], then on the other [pages] in order,
 * then the first cell of a new page at the end (as iOS does when Home is full), so picking the second app never does
 * nothing. A cell is free when no widget covers it ([blocked]), Home shows it ([shown]) and it holds nothing or one
 * of the two apps.
 */
fun newFolderCell(layout: HomeLayout, firstAppId: String, secondAppId: String, preferredPage: Int, pages: List<Int>,
                  blocked: Set<Int>, shown: (Int) -> Boolean): Int =
    (listOf(preferredPage) + pages.filter { it != preferredPage }).firstNotNullOfOrNull { page ->
        (0 until HOME_CELLS).map { homeCellIndex(page, it) }
            .firstOrNull { it !in blocked && shown(it) && layout.slotAt(it) in listOf(null, firstAppId, secondAppId) }
    } ?: homeCellIndex(layout.pageCount, 0)

/** Whether [appId] can go into a new folder: an app already in a folder can't, so Create Folder doesn't offer it. */
fun canStartFolderWith(layout: HomeLayout, appId: String) = layout.folders.none { appId in it.appIds }

fun renameFolder(layout: HomeLayout, folderId: String, title: String): HomeLayout {
    if (title.isBlank() || layout.folder(folderId) == null) return layout
    return layout.copy(folders = layout.folders.map { if (it.id == folderId) it.copy(title = title.trim()) else it })
}

fun addAppToFolder(layout: HomeLayout, folderId: String, appId: String, index: Int? = null): HomeLayout {
    if (appId.isBlank() || isReservedFolderId(appId)) return layout
    val sourceFolder = layout.folders.firstOrNull { appId in it.appIds }
    if (sourceFolder?.id == folderId) return layout
    if (layout.folder(folderId) == null) return layout
    val cleared = if (sourceFolder != null) removeAppFromFolder(layout, sourceFolder.id, appId, DropTarget.Remove)
        else layout.withoutShortcut(appId)
    val folder = cleared.folder(folderId) ?: return layout
    val slots = folder.slots().toMutableList()
    val vacancy = slots.indexOf(null)
    if (index == null && vacancy >= 0) slots[vacancy] = appId
    else slots.add((index ?: slots.size).coerceIn(0, slots.size), appId)
    return cleared.copy(folders = cleared.folders.map { if (it.id == folderId) it.withSlots(slots) else it })
}

/**
 * [appIds] into the folder, in the order given and after what is there, as one change: each is taken out of Home, the
 * dock or the folder it was in by [addAppToFolder], so apps already in this folder, ones that aren't real, and
 * repeats are skipped rather than moved or doubled.
 */
fun addAppsToFolder(layout: HomeLayout, folderId: String, appIds: List<String>): HomeLayout {
    if (layout.folder(folderId) == null) return layout
    return appIds.distinct().fold(layout) { current, appId -> addAppToFolder(current, folderId, appId) }
}

/** Destination of an original cell when one member is inserted at a different cell. */
internal fun folderInsertionIndex(index: Int, from: Int, to: Int): Int = when {
    index == from -> to
    from < index && index <= to -> index - 1
    to <= index && index < from -> index + 1
    else -> index
}

fun moveFolderApp(layout: HomeLayout, folderId: String, appId: String, index: Int): HomeLayout {
    val folder = layout.folder(folderId) ?: return layout
    val slots = folder.slots()
    val from = slots.indexOf(appId)
    // The last page can contain empty cells after its final saved app.
    val pageEnd = ((slots.size + 8) / 9) * 9
    if (from < 0 || index !in 0 until pageEnd || from == index) return layout
    val reordered = MutableList<String?>(maxOf(slots.size, index + 1)) { null }
    slots.forEachIndexed { oldIndex, member -> reordered[folderInsertionIndex(oldIndex, from, index)] = member }
    return layout.copy(folders = layout.folders.map { if (it.id == folderId) it.withSlots(reordered) else it })
}

/** Replaces a folder's whole member order at once, e.g. for a "Sort A-Z" action - [appIds] must be exactly the
 * folder's own members, reordered, so this can never add, drop, or duplicate one. */
fun reorderFolder(layout: HomeLayout, folderId: String, appIds: List<String>): HomeLayout {
    val folder = layout.folder(folderId) ?: return layout
    if (appIds.size != folder.appIds.size || appIds.toSet() != folder.appIds.toSet()) return layout
    return layout.copy(folders = layout.folders.map { if (it.id == folderId) it.copy(appIds = appIds, emptySlots = emptyList()) else it })
}

fun removeAppFromFolder(layout: HomeLayout, folderId: String, appId: String, target: DropTarget, appRows: Int = MAX_APP_ROWS, dockCapacity: Int = STANDARD_DOCK_SLOTS): HomeLayout {
    val folder = layout.folder(folderId) ?: return layout
    if (appId !in folder.appIds || target is DropTarget.Widget || target is DropTarget.Library) return layout
    val folderCell = layout.indexOfShortcut(folderId)
    val occupant = when (target) {
        is DropTarget.Home -> {
            if (homeCellPage(target.index) !in -1..layout.pageCount || target.index in widgetCellsForFolders(layout)) return layout
            layout.slotAt(target.index)
        }
        is DropTarget.Dock -> {
            val last = if (layout.dock.size < dockCapacity) layout.dock.size else layout.dock.lastIndex
            if (target.index !in 0..last) return layout
            layout.dock.getOrNull(target.index)
        }
        else -> null
    }
    if (occupant != null) {
        if (isReservedFolderId(occupant)) return layout
        // The target's old app takes the vacated folder slot. Clear a second Home/dock
        // shortcut for that app before making it a folder member.
        val cleared = layout.withoutShortcut(occupant)
        val swapped = when (target) {
            is DropTarget.Home -> cleared.withSlot(target.index, appId)
            is DropTarget.Dock -> cleared.copy(dock = cleared.dock.mapIndexed { i, id -> if (i == target.index) appId else id })
            else -> return layout
        }
        return swapped.copy(folders = swapped.folders.map {
            if (it.id == folderId) it.withSlots(it.slots().map { child -> if (child == appId) occupant else child }) else it
        })
    }
    val remainingSlots = folder.slots().map { it?.takeUnless(appId::equals) }
    val remaining = remainingSlots.filterNotNull()
    var next = when (remaining.size) {
        0 -> layout.withoutShortcut(folderId).copy(folders = layout.folders.filterNot { it.id == folderId })
        1 -> (folderCell?.let { layout.withSlot(it, remaining.single()) }
            // A folder in the dock has no Home cell: its last app takes the dock place instead,
            // so the place never keeps an id whose folder is gone.
            ?: layout.dock.indexOf(folderId).takeIf { it >= 0 }?.let { dockIndex ->
                layout.copy(dock = layout.dock.mapIndexed { i, id -> if (i == dockIndex) remaining.single() else id })
            } ?: layout)
            .copy(folders = layout.folders.filterNot { it.id == folderId })
        else -> layout.copy(folders = layout.folders.map { if (it.id == folderId) it.withSlots(remainingSlots) else it })
    }
    if (target == DropTarget.Remove) return next
    if (target is DropTarget.Home && target.index == folderCell) return layout
    val placed = dropApp(next, appId, target, appRows, dockCapacity)
    return if (placed == next) layout else placed
}

/**
 * Takes a folder off Home (the minus on its corner while icons wiggle): its place empties and the folder goes, while its apps
 * stay installed, as removing a single app from Home does. Undo brings the folder back whole.
 */
fun removeFolder(layout: HomeLayout, folderId: String): HomeLayout {
    if (layout.folder(folderId) == null) return layout
    return layout.withoutShortcut(folderId).copy(folders = layout.folders.filterNot { it.id == folderId })
}

fun reconcileFolders(layout: HomeLayout, removedAppIds: Set<String>): HomeLayout {
    var next = layout
    removedAppIds.forEach { appId ->
        next.folders.firstOrNull { appId in it.appIds }?.let { folder ->
            next = removeAppFromFolder(next, folder.id, appId, DropTarget.Remove)
        }
    }
    // Dissolving a folder can promote its final child back into the folder's cell. When
    // several children disappear in the same refresh, remove every authoritative ID once
    // more after all folder transitions so iteration order cannot resurrect a shortcut.
    return removedAppIds.fold(next) { current, appId -> current.withoutShortcut(appId) }
}

private fun widgetCellsForFolders(layout: HomeLayout) = layout.widgetPlacements
    .flatMapTo(mutableSetOf()) { it.coveredIndices() }
