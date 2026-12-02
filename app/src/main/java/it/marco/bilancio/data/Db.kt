package it.marco.bilancio.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.LocalDate

data class Category(val id: Long, val name: String, val fixed: Boolean, val sort: Int, val icon: String = "")

data class Expense(
    val id: Long,
    val amountCents: Long,
    val categoryId: Long,
    val date: LocalDate,
    val description: String
)

data class Budget(val id: Long, val amountCents: Long, val start: LocalDate, val end: LocalDate)

data class DefaultCategory(val name: String, val fixed: Boolean, val icon: String)

/** Categorie iniziali: nome, "spesa fissa" (esclusa dal neon) e icona. */
val DEFAULT_CATEGORIES: List<DefaultCategory> = listOf(
    DefaultCategory("Alimentari e casa", false, "cart"),
    DefaultCategory("Carburante", false, "fuel"),
    DefaultCategory("Utenze", true, "bulb"),
    DefaultCategory("Manutenzione auto", false, "car"),
    DefaultCategory("Spese personali", false, "person"),
    DefaultCategory("Spese extra figli", false, "child"),
    DefaultCategory("Salute e farmacia", false, "pharmacy"),
    DefaultCategory("Animali", false, "pets"),
    DefaultCategory("Abbigliamento e calzature", false, "clothes"),
    DefaultCategory("Abbonamenti", true, "subscriptions"),
    DefaultCategory("Assicurazioni e tasse", true, "shield"),
    DefaultCategory("Casa – manutenzione", false, "tools"),
    DefaultCategory("Trasporti", false, "bus"),
    DefaultCategory("Regali e ricorrenze", false, "gift"),
    DefaultCategory("Altro", false, "more")
)

class Db(context: Context) : SQLiteOpenHelper(context, "bilancio.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE categories (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, " +
                "fixed INTEGER NOT NULL DEFAULT 0, sort INTEGER NOT NULL DEFAULT 0, icon TEXT NOT NULL DEFAULT '')"
        )
        db.execSQL(
            "CREATE TABLE expenses (id INTEGER PRIMARY KEY AUTOINCREMENT, amount INTEGER NOT NULL, " +
                "category_id INTEGER NOT NULL, date TEXT NOT NULL, description TEXT NOT NULL DEFAULT '')"
        )
        db.execSQL("CREATE INDEX idx_expenses_date ON expenses(date)")
        db.execSQL(
            "CREATE TABLE budgets (id INTEGER PRIMARY KEY AUTOINCREMENT, amount INTEGER NOT NULL, " +
                "start_date TEXT NOT NULL, end_date TEXT NOT NULL)"
        )
        DEFAULT_CATEGORIES.forEachIndexed { i, d ->
            val v = ContentValues()
            v.put("name", d.name)
            v.put("fixed", if (d.fixed) 1 else 0)
            v.put("sort", i)
            v.put("icon", d.icon)
            db.insert("categories", null, v)
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            // Versione 2: icona per ogni categoria
            db.execSQL("ALTER TABLE categories ADD COLUMN icon TEXT NOT NULL DEFAULT ''")
            for (d in DEFAULT_CATEGORIES) {
                val v = ContentValues()
                v.put("icon", d.icon)
                db.update("categories", v, "name = ?", arrayOf(d.name))
            }
        }
    }

    // ---------- Categorie ----------

    fun categories(): List<Category> =
        readableDatabase.rawQuery("SELECT id, name, fixed, sort, icon FROM categories ORDER BY sort, id", null).use { c ->
            val list = ArrayList<Category>()
            while (c.moveToNext()) list.add(Category(c.getLong(0), c.getString(1), c.getInt(2) == 1, c.getInt(3), c.getString(4) ?: ""))
            list
        }

    fun addCategory(name: String, fixed: Boolean, icon: String) {
        val next = readableDatabase.rawQuery("SELECT COALESCE(MAX(sort), -1) + 1 FROM categories", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
        val v = ContentValues()
        v.put("name", name)
        v.put("fixed", if (fixed) 1 else 0)
        v.put("sort", next)
        v.put("icon", icon)
        writableDatabase.insert("categories", null, v)
    }

    fun updateCategory(id: Long, name: String, fixed: Boolean, icon: String) {
        val v = ContentValues()
        v.put("name", name)
        v.put("fixed", if (fixed) 1 else 0)
        v.put("icon", icon)
        writableDatabase.update("categories", v, "id = ?", arrayOf(id.toString()))
    }

    fun expenseCount(categoryId: Long): Int =
        readableDatabase.rawQuery("SELECT COUNT(*) FROM expenses WHERE category_id = ?", arrayOf(categoryId.toString())).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }

    fun deleteCategory(id: Long) {
        writableDatabase.delete("categories", "id = ?", arrayOf(id.toString()))
    }

    // ---------- Spese ----------

    private fun readExpense(c: Cursor): Expense =
        Expense(c.getLong(0), c.getLong(1), c.getLong(2), LocalDate.parse(c.getString(3)), c.getString(4) ?: "")

    fun expensesBetween(start: LocalDate, end: LocalDate, categoryId: Long? = null): List<Expense> {
        val sql = StringBuilder("SELECT id, amount, category_id, date, description FROM expenses WHERE date >= ? AND date <= ?")
        val args = mutableListOf(start.toString(), end.toString())
        if (categoryId != null) {
            sql.append(" AND category_id = ?")
            args.add(categoryId.toString())
        }
        sql.append(" ORDER BY date DESC, id DESC")
        return readableDatabase.rawQuery(sql.toString(), args.toTypedArray()).use { c ->
            val list = ArrayList<Expense>()
            while (c.moveToNext()) list.add(readExpense(c))
            list
        }
    }

    fun sumBetween(start: LocalDate, end: LocalDate): Long =
        readableDatabase.rawQuery(
            "SELECT COALESCE(SUM(amount), 0) FROM expenses WHERE date >= ? AND date <= ?",
            arrayOf(start.toString(), end.toString())
        ).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }

    fun expense(id: Long): Expense? =
        readableDatabase.rawQuery(
            "SELECT id, amount, category_id, date, description FROM expenses WHERE id = ?",
            arrayOf(id.toString())
        ).use { c -> if (c.moveToFirst()) readExpense(c) else null }

    fun saveExpense(e: Expense) {
        val v = ContentValues()
        v.put("amount", e.amountCents)
        v.put("category_id", e.categoryId)
        v.put("date", e.date.toString())
        v.put("description", e.description)
        if (e.id == 0L) writableDatabase.insert("expenses", null, v)
        else writableDatabase.update("expenses", v, "id = ?", arrayOf(e.id.toString()))
    }

    fun deleteExpense(id: Long) {
        writableDatabase.delete("expenses", "id = ?", arrayOf(id.toString()))
    }

    // ---------- Budget ----------

    private fun readBudget(c: Cursor): Budget =
        Budget(c.getLong(0), c.getLong(1), LocalDate.parse(c.getString(2)), LocalDate.parse(c.getString(3)))

    /** Tutti i periodi, dal più recente. Il primo è quello attuale. */
    fun budgets(): List<Budget> =
        readableDatabase.rawQuery("SELECT id, amount, start_date, end_date FROM budgets ORDER BY id DESC", null).use { c ->
            val list = ArrayList<Budget>()
            while (c.moveToNext()) list.add(readBudget(c))
            list
        }

    fun currentBudget(): Budget? = budgets().firstOrNull()

    fun budget(id: Long): Budget? =
        readableDatabase.rawQuery(
            "SELECT id, amount, start_date, end_date FROM budgets WHERE id = ?",
            arrayOf(id.toString())
        ).use { c -> if (c.moveToFirst()) readBudget(c) else null }

    fun saveBudget(b: Budget) {
        val v = ContentValues()
        v.put("amount", b.amountCents)
        v.put("start_date", b.start.toString())
        v.put("end_date", b.end.toString())
        if (b.id == 0L) writableDatabase.insert("budgets", null, v)
        else writableDatabase.update("budgets", v, "id = ?", arrayOf(b.id.toString()))
    }
}
