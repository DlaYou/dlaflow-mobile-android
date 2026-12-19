package pl.dlaflow.mobile.core.network

internal fun <Page, Item, Cursor : Any, Key> refreshLoadedPages(
    first: Page,
    retainedItemCount: Int,
    itemsOf: (Page) -> List<Item>,
    nextOf: (Page) -> Cursor?,
    keyOf: (Item) -> Key,
    load: (Cursor) -> Page,
    combine: (Page, List<Item>, Cursor?) -> Page,
): Page {
    val items = itemsOf(first).associateByTo(linkedMapOf(), keyOf)
    val seenCursors = mutableSetOf<Cursor>()
    var next = nextOf(first)
    while (items.size < retainedItemCount) {
        val cursor = next ?: break
        if (!seenCursors.add(cursor)) break
        val page = load(cursor)
        val previousSize = items.size
        itemsOf(page).forEach { items[keyOf(it)] = it }
        next = nextOf(page)
        if (items.size == previousSize) break
    }
    return combine(first, items.values.toList(), next?.takeUnless { it in seenCursors })
}
