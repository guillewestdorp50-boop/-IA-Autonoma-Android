package com.vigia.cuaderno

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Note(val id: Long, val title: String, val body: String, val stamp: String)
data class Task(val id: Long, val text: String, val done: Boolean)
data class Gear(val id: Long, val name: String, val quantity: Int)

class Store(context: Context) : SQLiteOpenHelper(context, "vigia.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE notes(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT NOT NULL,body TEXT NOT NULL,stamp TEXT NOT NULL)")
        db.execSQL("CREATE TABLE tasks(id INTEGER PRIMARY KEY AUTOINCREMENT,text TEXT NOT NULL,done INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE gear(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,quantity INTEGER NOT NULL DEFAULT 1)")
        db.execSQL("CREATE INDEX notes_stamp_idx ON notes(stamp)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) { }
    fun addNote(title: String, body: String) {
        val v = ContentValues().apply { put("title", title); put("body", body); put("stamp", System.currentTimeMillis().toString()) }
        writableDatabase.insertOrThrow("notes", null, v)
    }
    fun notes(): List<Note> {
        val out = mutableListOf<Note>()
        readableDatabase.rawQuery("SELECT id,title,body,stamp FROM notes ORDER BY id DESC", null).use { c ->
            while (c.moveToNext()) out += Note(c.getLong(0), c.getString(1), c.getString(2), c.getString(3))
        }
        return out
    }
    fun addTask(text: String) { writableDatabase.insertOrThrow("tasks", null, ContentValues().apply { put("text", text); put("done", 0) }) }
    fun tasks(): List<Task> {
        val out = mutableListOf<Task>()
        readableDatabase.rawQuery("SELECT id,text,done FROM tasks ORDER BY done,id DESC", null).use { c ->
            while (c.moveToNext()) out += Task(c.getLong(0), c.getString(1), c.getInt(2) == 1)
        }
        return out
    }
    fun toggleTask(id: Long, done: Boolean) { writableDatabase.update("tasks", ContentValues().apply { put("done", if (done) 1 else 0) }, "id=?", arrayOf(id.toString())) }
    fun addGear(name: String, quantity: Int) {
        val v = ContentValues().apply { put("name", name); put("quantity", quantity.coerceAtLeast(1)) }
        writableDatabase.insertOrThrow("gear", null, v)
    }
    fun gear(): List<Gear> {
        val out = mutableListOf<Gear>()
        readableDatabase.rawQuery("SELECT id,name,quantity FROM gear ORDER BY name COLLATE NOCASE", null).use { c ->
            while (c.moveToNext()) out += Gear(c.getLong(0), c.getString(1), c.getInt(2))
        }
        return out
    }
    fun exportText(): String = buildString {
        appendLine("VIGÍA · RESPALDO DE CAMPO")
        appendLine("Exportado: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date())}")
        appendLine("\n=== BITÁCORA ===")
        notes().forEach { appendLine("\n[${it.title}]\n${it.body}") }
        appendLine("\n=== TAREAS ===")
        tasks().forEach { appendLine("${if (it.done) "[x]" else "[ ]"} ${it.text}") }
        appendLine("\n=== EQUIPO ===")
        gear().forEach { appendLine("${it.name}: ${it.quantity}") }
    }
}
