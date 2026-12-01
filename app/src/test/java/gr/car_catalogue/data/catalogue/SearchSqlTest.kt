package gr.car_catalogue.data.catalogue

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchSqlTest {

    @Test
    fun wordsBecomeQuotedPrefixes() {
        assertEquals("\"corolla*\" \"1.8*\" \"hybrid*\"", SearchSql.ftsExpression("Corolla 1.8 Hybrid"))
        assertEquals("\"c-hr*\"", SearchSql.ftsExpression("  C-HR "))
        assertNull(SearchSql.ftsExpression("   "))
    }

    @Test
    fun ftsOperatorsInUserTextAreNeutralised() {
        val e = SearchSql.ftsExpression("\"yaris\" OR* -aygo")!!
        assertFalse(e.contains("\"\""))
        assertEquals("\"yaris*\" \"or*\" \"-aygo*\"", e)
    }

    @Test
    fun noFiltersNoWhere() {
        val (where, args) = SearchSql.where("", SearchFilters())
        assertEquals("", where)
        assertTrue(args.isEmpty())
    }

    @Test
    fun filtersBecomeParameters() {
        val f = SearchFilters(
            brandIds = setOf("toyota", "lexus"),
            yearFrom = 2005, yearTo = 2010,
            fuels = setOf(Fuel.HYBRID),
            transmissions = setOf(Transmission.AUTOMATIC),
            ccMax = 2000, hpMin = 100,
        )
        val (where, args) = SearchSql.where("prius", f)
        assertTrue(where.startsWith("WHERE v.rowid IN (SELECT docid FROM variant_fts WHERE variant_fts MATCH ?)"))
        assertTrue(where.contains("v.brand_id IN (?,?)"))
        assertTrue(where.contains("v.year_to >= ? AND v.year_from <= ?"))
        assertEquals(listOf<Any>("\"prius*\"", "lexus", "toyota", "HYBRID", "AUTOMATIC", 2005, 2010, 2000, 100), args)
        assertEquals(6, f.activeCount)
    }

    @Test
    fun countQueryUsesSameFilters() {
        val q = SearchSql.count("yaris", SearchFilters(fuels = setOf(Fuel.PETROL)))
        assertTrue(q.sql.startsWith("SELECT COUNT(*) FROM variant v WHERE"))
        assertEquals(2, q.argCount)
    }
}
