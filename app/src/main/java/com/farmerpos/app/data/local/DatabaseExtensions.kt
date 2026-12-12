package com.farmerpos.app.data.local

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase

internal fun <T> SQLiteDatabase.inTransaction(
    block: SQLiteDatabase.() -> T
): T {

    beginTransaction()

    try {

        val result = block(this)

        setTransactionSuccessful()

        return result

    } finally {

        endTransaction()
    }
}

internal fun SQLiteDatabase.updateOrInsertById(
    table: String,
    id: String,
    values: ContentValues
) {

    check(inTransaction()) {
        "Update or insert requires a transaction"
    }

    val updatedRows = update(
        table,
        values,
        "id = ?",
        arrayOf(id)
    )

    if (updatedRows == 0) {

        val insertValues = ContentValues(values).apply {
            put("id", id)
        }

        insertOrThrow(
            table,
            null,
            insertValues
        )
    }
}
