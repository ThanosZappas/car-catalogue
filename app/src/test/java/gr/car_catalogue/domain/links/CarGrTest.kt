package gr.car_catalogue.domain.links

import org.junit.Assert.assertEquals
import org.junit.Test

class CarGrTest {
    @Test
    fun modelPagesFollowCarGrSlugs() {
        // Patterns seen on car.gr search pages (2026-12-01).
        assertEquals("https://www.car.gr/used-cars/toyota/corolla.html", CarGr.searchUrl("toyota", "Corolla", true))
        assertEquals("https://www.car.gr/used-cars/toyota/c-hr.html", CarGr.searchUrl("toyota", "C-HR", true))
        assertEquals("https://www.car.gr/used-cars/toyota/yaris_cross.html", CarGr.searchUrl("toyota", "Yaris Cross", true))
    }

    @Test
    fun brandPageWhenNoModelPages() {
        assertEquals("https://www.car.gr/used-cars/mercedes.html", CarGr.searchUrl("mercedes", "C-Class", false))
        assertEquals("https://www.car.gr/used-cars/toyota.html", CarGr.searchUrl("toyota", "", true))
    }

    @Test
    fun punctuationIsDropped() {
        assertEquals("prius", CarGr.slug("Prius+"))
        assertEquals("eny1", CarGr.slug("e:Ny1"))
    }
}
