package dev.nexus.hub

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray

data class Item(val id: String, val thread: String, val title: String, val source: String, val channel: String, val decision: Decision, val time: Long, val body: String = "")
data class Run(val time: Long, val status: String)
class Store private constructor(context: Context) : SQLiteOpenHelper(context, "nexus.db", null, 4) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE inbox(mode TEXT,id TEXT,thread TEXT,title TEXT,source TEXT,channel TEXT,category TEXT,score INTEGER,at INTEGER,body TEXT NOT NULL DEFAULT '',PRIMARY KEY(mode,id))")
        db.execSQL("CREATE TABLE runs(at INTEGER,status TEXT)")
        createMemory(db)
    }
    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
        if (old < 2) db.execSQL("ALTER TABLE inbox ADD COLUMN body TEXT NOT NULL DEFAULT ''")
        if (old < 3) createMemory(db)
        // Version 3 kept the strongest score; version 4 keeps the sum, so approximate it from that.
        else if (old < 4) db.execSQL("UPDATE memory SET score=score*seen")
    }
    private fun createMemory(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE memory(who TEXT,source TEXT,name TEXT,seen INTEGER,opened INTEGER,dismissed INTEGER,score INTEGER,category TEXT,last INTEGER,PRIMARY KEY(who,source))")
    }
    /** Adds an observation to what is already remembered about this sender in this source. */
    fun learn(fact: Fact) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val old = facts("who=? AND source=?", arrayOf(fact.who, fact.source)).firstOrNull()
            put(db, if (old == null) fact else fact.copy(
                seen = old.seen + fact.seen, opened = old.opened + fact.opened, dismissed = old.dismissed + fact.dismissed,
                total = old.total + fact.total, category = fact.category,
                last = maxOf(old.last, fact.last)))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    /** Records that an already remembered sender's alert was opened or swiped away. */
    fun react(who: String, source: String, opened: Boolean) {
        val column = if (opened) "opened" else "dismissed"
        writableDatabase.execSQL("UPDATE memory SET $column=$column+1 WHERE who=? AND source=?", arrayOf(who, source))
    }
    /** A mail scan re-reads the same messages, so it replaces its earlier result. */
    fun replaceSource(source: String, facts: List<Fact>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("memory", "source=?", arrayOf(source))
            facts.forEach { put(db, it) }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    private fun put(db: SQLiteDatabase, f: Fact) {
        val values = ContentValues().apply {
            put("who", f.who); put("source", f.source); put("name", f.name); put("seen", f.seen); put("opened", f.opened)
            put("dismissed", f.dismissed); put("score", f.total); put("category", f.category); put("last", f.last)
        }
        db.insertWithOnConflict("memory", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }
    fun facts(where: String = "1", args: Array<String> = emptyArray()): List<Fact> = readableDatabase.rawQuery(
        "SELECT who,source,name,seen,opened,dismissed,score,category,last FROM memory WHERE $where", args
    ).use { c -> buildList {
        while (c.moveToNext()) add(Fact(c.getString(0),c.getString(1),c.getString(2),c.getInt(3),c.getInt(4),c.getInt(5),c.getInt(6),c.getString(7),c.getLong(8)))
    } }
    fun person(who: String): Person? = Memory.people(facts("who=?", arrayOf(who))).firstOrNull()
    fun forget() { writableDatabase.delete("memory", null, null) }
    fun insert(mode: String, item: Item): Boolean {
        val values = ContentValues().apply {
            put("mode", mode); put("id", item.id); put("thread", item.thread); put("title", item.title)
            put("source", item.source); put("channel", item.channel); put("category", item.decision.category)
            put("score", item.decision.score); put("at", item.time); put("body", item.body)
        }
        return writableDatabase.insertWithOnConflict("inbox", null, values, SQLiteDatabase.CONFLICT_IGNORE) != -1L
    }
    fun seed(context: Context) {
        val demo = JSONArray(context.assets.open("demo.json").bufferedReader().use { it.readText() })
        val rules = Rules.load(context)
        for (i in 0 until demo.length()) {
            val s = demo.getJSONObject(i)
            insert("demo", Item(s.getString("id"), s.getString("thread"), s.getString("title"), s.getString("sender"), s.getString("channel"),
                rules.decide(s.getString("title") + " " + s.getString("preview"), s.getBoolean("critical")),
                java.time.Instant.parse(s.getString("at")).toEpochMilli()))
        }
    }
    fun items(mode: String): List<Item> = readableDatabase.rawQuery(
        "SELECT id,thread,title,source,channel,category,score,at,body FROM inbox WHERE mode=? ORDER BY at DESC,id LIMIT 500", arrayOf(mode)
    ).use { c -> buildList {
        while (c.moveToNext()) add(Item(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4),Decision(c.getString(5),c.getInt(6)),c.getLong(7),c.getString(8)))
    } }
    fun points(mode: String): List<Point> = readableDatabase.rawQuery(
        "SELECT at,score,source,category FROM inbox WHERE mode=?", arrayOf(mode)
    ).use { c -> buildList { while (c.moveToNext()) add(Point(c.getLong(0),c.getInt(1),c.getString(2),c.getString(3))) } }
    fun counts(): Map<String,Int> = readableDatabase.rawQuery(
        "SELECT category,count(*) FROM inbox WHERE mode='device' GROUP BY category",null
    ).use { c -> buildMap { while(c.moveToNext()) put(c.getString(0),c.getInt(1)) } }
    fun apps(): List<String> = readableDatabase.rawQuery(
        "SELECT source FROM inbox WHERE mode='device' AND source!='Device' GROUP BY source ORDER BY count(*) DESC LIMIT 30",null
    ).use { c -> buildList { while(c.moveToNext()) add(c.getString(0)) } }
    /** Removes stored sender and message text while keeping the routing record. */
    fun redact() { writableDatabase.execSQL("UPDATE inbox SET title=category||' update', body='' WHERE mode='device'") }
    fun sweep() {
        writableDatabase.execSQL("DELETE FROM inbox WHERE mode='device' AND at < ?", arrayOf(System.currentTimeMillis()-7*86400000L))
        writableDatabase.execSQL("DELETE FROM memory WHERE last < ?", arrayOf(System.currentTimeMillis()-90*86400000L))
        writableDatabase.execSQL("DELETE FROM runs WHERE rowid NOT IN (SELECT rowid FROM runs ORDER BY rowid DESC LIMIT 50)")
    }
    fun log(status: String) { writableDatabase.execSQL("INSERT INTO runs VALUES(?,?)",arrayOf(System.currentTimeMillis(),status)) }
    fun history(): List<Run> = readableDatabase.rawQuery("SELECT at,status FROM runs ORDER BY rowid DESC LIMIT 20",null).use { c ->
        buildList { while(c.moveToNext()) add(Run(c.getLong(0),c.getString(1))) }
    }
    companion object {
        @Volatile private var instance: Store? = null
        fun get(context: Context) = instance ?: synchronized(this) {
            instance ?: Store(context.applicationContext).also { instance = it }
        }
    }
}
