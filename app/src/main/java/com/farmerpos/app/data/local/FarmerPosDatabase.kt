package com.farmerpos.app.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper

class FarmerPosDatabase(
    context: Context,
    databaseName: String = DatabaseSchema.DATABASE_NAME
) : SQLiteOpenHelper(
    context.applicationContext,
    databaseName,
    null,
    DatabaseSchema.DATABASE_VERSION
) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)

        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {

        db.execSQL(DatabaseSchema.CREATE_CATEGORIES)
        db.execSQL(DatabaseSchema.CREATE_MENU_ITEMS)
        db.execSQL(DatabaseSchema.CREATE_ORDERS)
        db.execSQL(DatabaseSchema.CREATE_ORDER_ITEMS)

        db.execSQL(
            DatabaseSchema.CREATE_MENU_CATEGORY_INDEX
        )

        db.execSQL(
            DatabaseSchema.CREATE_ORDER_TABLE_INDEX
        )
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {

        throw SQLiteException(
            "Missing database migration: " +
                    "$oldVersion -> $newVersion"
        )
    }
}
