package com.farmerpos.app.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper

class FarmerPosDatabase(context: Context, databaseName: String = DatabaseSchema.DATABASE_NAME) :
    SQLiteOpenHelper(context.applicationContext, databaseName, null, DatabaseSchema.DATABASE_VERSION) {
    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }
    override fun onCreate(db: SQLiteDatabase) {
        listOf(DatabaseSchema.CREATE_CATEGORIES, DatabaseSchema.CREATE_MENU_ITEMS,
            DatabaseSchema.CREATE_ORDERS, DatabaseSchema.CREATE_ORDER_ITEMS,
            DatabaseSchema.CREATE_MENU_CATEGORY_INDEX, DatabaseSchema.CREATE_ORDER_TABLE_INDEX)
            .forEach { db.execSQL(it) }
        migrate1To2(db)
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion == 1 && newVersion == 2) migrate1To2(db)
        else throw SQLiteException("Missing database migration: $oldVersion -> $newVersion")
    }
    private fun migrate1To2(db: SQLiteDatabase) {
        // SQLiteOpenHelper wraps creation/upgrade in a transaction.
        DatabaseSchema.MIGRATION_1_2.forEach { db.execSQL(it) }
    }
}
