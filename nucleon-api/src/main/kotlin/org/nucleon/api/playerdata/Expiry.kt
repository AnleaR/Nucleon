package org.nucleon.api.playerdata

import kotlin.time.Duration

/**
 * Срок жизни записи данных игрока. Типобезопасная замена старым магическим
 * числам (`-1` вечно, `-2` до вайпа): перепутать или передать «мусор» нельзя.
 */
sealed interface Expiry {

    /** Никогда не истекает. */
    data object Never : Expiry

    /** Живёт до следующего вайпа сервера (по времени не истекает). */
    data object UntilWipe : Expiry

    /** Истекает через [duration] после записи. */
    data class After(val duration: Duration) : Expiry
}
