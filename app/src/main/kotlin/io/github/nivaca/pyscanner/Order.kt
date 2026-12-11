// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * El orden de las páginas: mover una, llevar varias al principio o al
 * final, invertir el orden, ordenar por fecha e intercalar anversos y
 * reversos. Funciones puras, sobre listas cualesquiera, para probarlas sin
 * Android.
 */
package io.github.nivaca.pyscanner

import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale

/** The list with the element at [from] taken out and put at [to]. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from !in indices || to !in indices || from == to) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

/** The chosen elements first, then the rest; each group keeps its order. */
fun <T> List<T>.chosenFirst(chosen: (T) -> Boolean): List<T> = filter(chosen) + filterNot(chosen)

/** The rest first, then the chosen elements; each group keeps its order. */
fun <T> List<T>.chosenLast(chosen: (T) -> Boolean): List<T> = filterNot(chosen) + filter(chosen)

/**
 * Fronts and backs put together. The first half of the list are the fronts
 * of the sheets, the second half their backs: front 1, back 1, front 2,
 * back 2... With [backsReversed] the backs came from the last sheet to the
 * first, as when the stack is turned over. An odd count leaves the last
 * front without a back.
 */
fun <T> List<T>.interleaved(backsReversed: Boolean): List<T> {
    // Los anversos se quedan con la página de más
    val fronts = take((size + 1) / 2)
    val backs = drop(fronts.size).let { if (backsReversed) it.reversed() else it }
    return buildList {
        fronts.forEachIndexed { i, front ->
            add(front)
            if (i < backs.size) add(backs[i])
        }
    }
}

/**
 * When a photo was taken, from its EXIF fields: [date] as
 * "2026:12:11 15:33:02" and [offset] as "-05:00", if there is one (else the
 * phone's time zone). Null if there is no date or it cannot be read.
 */
fun exifTime(date: String?, offset: String?): Long? {
    // Las cámaras sin reloj escriben ceros o espacios
    if (date.isNullOrBlank() || date.startsWith("0000")) return null
    val zoned = offset != null && Regex("""[+-]\d\d:\d\d""").matches(offset)
    val format = SimpleDateFormat(if (zoned) "yyyy:MM:dd HH:mm:ssXXX" else "yyyy:MM:dd HH:mm:ss", Locale.ROOT)
    format.isLenient = false
    return try {
        format.parse(if (zoned) date.trim() + offset else date.trim())?.time
    } catch (_: ParseException) {
        null
    }
}
