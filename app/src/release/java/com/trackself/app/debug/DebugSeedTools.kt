package com.trackself.app.debug

import com.trackself.app.data.db.TrackSelfDatabase
import com.trackself.app.data.repository.TrackSelfRepository

/**
 * Release stub: same symbols as `src/debug`, no fake data and no effect.
 * [isAvailable] is a constant so that R8 also strips the debug card from the APK.
 */
@Suppress("UNUSED_PARAMETER")
object DebugSeedTools {
    const val isAvailable: Boolean = false

    suspend fun seedTestData(db: TrackSelfDatabase, repository: TrackSelfRepository) = Unit

    suspend fun clearUserData(db: TrackSelfDatabase) = Unit
}
