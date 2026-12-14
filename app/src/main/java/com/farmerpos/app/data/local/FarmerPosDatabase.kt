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
        migrate2To3(db)
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion !in 1..2 || newVersion != 3)
            throw SQLiteException("Missing database migration: $oldVersion -> $newVersion")
        if (oldVersion == 1) migrate1To2(db)
        migrate2To3(db)
    }
    private fun migrate2To3(db: SQLiteDatabase) { DatabaseSchema.MIGRATION_2_3.forEach { db.execSQL(it) } }
    private fun migrate1To2(db: SQLiteDatabase) {
        // SQLiteOpenHelper wraps creation/upgrade in a transaction.
        DatabaseSchema.MIGRATION_1_2.forEach { db.execSQL(it) }
    }
}
