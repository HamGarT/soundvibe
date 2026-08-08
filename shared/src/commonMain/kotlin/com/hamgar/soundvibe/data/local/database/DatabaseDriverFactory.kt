package com.hamgar.soundvibe.data.local.database

import app.cash.sqldelight.db.SqlDriver

internal const val DATABASE_NAME = "soundvibe.db"

/**
 * Opens the SQLite file. The only platform-specific part of persistence — everything above
 * this (schema, queries, repositories) is common code.
 *
 * A single instance lives in the DI graph: SQLite connections are expensive to open and
 * SQLDelight expects one driver per database for the lifetime of the process.
 */
expect class DatabaseDriverFactory {
    fun create(): SqlDriver
}
