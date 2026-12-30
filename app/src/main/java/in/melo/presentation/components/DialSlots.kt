/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

const val DIAL_SLOT_BLANK = -1
const val DIAL_SLOT_LUCKY = -2
const val DIAL_SLOT_HISTORY = -3

/**
 * What is in each place of a Speed Dial, page after page: an entry's index, or one of the
 * DIAL_SLOT_ values. Entries keep their order, and no more than [most] of them are shown unless
 * a pin comes later. The dice take the first page's last place and History the last page's (just
 * before the dice on a one-page dial). With [trim], a last page that would be partly empty is
 * left off with the suggestions on it, unless that would drop a pin or leave nothing. A one-page
 * dial ends where its tiles do, with no gaps before the actions.
 */
fun dialSlots(
    count: Int,
    lucky: Boolean,
    history: Boolean,
    pageSize: Int,
    most: Int,
    trim: Boolean,
    isPinned: (Int) -> Boolean = { false },
): IntArray {
    val actions = (if (lucky) 1 else 0) + (if (history) 1 else 0)
    val lastPin = (count - 1 downTo 0).firstOrNull(isPinned) ?: -1
    var items = count.coerceAtMost(maxOf(most, lastPin + 1)).coerceAtLeast(0)
    var needed = items + actions
    if (needed == 0) return IntArray(0)
    val spill = needed % pageSize
    if (trim && needed > pageSize && spill != 0) {
        val trimmed = items - spill
        if (trimmed > 0 && trimmed > lastPin) {
            items = trimmed
            needed = items + actions
        }
    }
    if (needed <= pageSize) {
        // One page: the entries, then History, then the dice, with nothing between.
        return IntArray(needed) { at ->
            when {
                at < items -> at
                history && at == items -> DIAL_SLOT_HISTORY
                else -> DIAL_SLOT_LUCKY
            }
        }
    }
    val pages = (needed + pageSize - 1) / pageSize
    val slots = IntArray(pages * pageSize) { DIAL_SLOT_BLANK }
    if (lucky) slots[pageSize - 1] = DIAL_SLOT_LUCKY
    if (history) slots[slots.lastIndex] = DIAL_SLOT_HISTORY
    var next = 0
    for (slot in slots.indices) {
        if (next >= items) break
        if (slots[slot] == DIAL_SLOT_BLANK) slots[slot] = next++
    }
    return slots
}
