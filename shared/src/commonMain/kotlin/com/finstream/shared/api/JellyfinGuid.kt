package com.finstream.shared.api

import com.finstream.shared.model.BaseItemDto

/**
 * Jellyfin may serialize item ids with or without dashes (`D` vs `N` guid format).
 * FinStream plugin Top10 uses dashed ids; `/Items` responses often omit dashes.
 */
fun normalizeJellyfinGuid(id: String): String =
    id.lowercase().replace("-", "")

/**
 * Preserves [requestedIds] order while matching [items] by normalized guid.
 */
fun matchItemsByRequestedIds(
    requestedIds: List<String>,
    items: List<BaseItemDto>,
): List<BaseItemDto> {
    val byId = items.associateBy { normalizeJellyfinGuid(it.id) }
    return requestedIds.mapNotNull { byId[normalizeJellyfinGuid(it)] }
}
