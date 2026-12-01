"""Unit tests for the pipeline's decision rules.  Run: python3 -m unittest discover -s tools/pipeline"""
from __future__ import annotations

import unittest

import build
import build_db


class FuelTest(unittest.TestCase):
    def row(self, fuel, hybrid=None, **kw):
        return {"brandstof_omschrijving": fuel, "klasse_hybride_elektrisch_voertuig": hybrid, **kw}

    def test_plain_fuels(self):
        self.assertEqual(build.resolve_fuel([self.row("Benzine")], {"B"})[0], "PETROL")
        self.assertEqual(build.resolve_fuel([self.row("Diesel")], {"D"})[0], "DIESEL")
        self.assertEqual(build.resolve_fuel([self.row("Elektriciteit")], {"E"})[0], "ELECTRIC")

    def test_hybrids(self):
        rows = [self.row("Benzine", "NOVC-HEV"), self.row("Elektriciteit", "NOVC-HEV")]
        self.assertEqual(build.resolve_fuel(rows, {"B", "E"})[:2], ("HYBRID", "Petrol hybrid"))
        rows = [self.row("Elektriciteit", "OVC-HEV"), self.row("Benzine", "OVC-HEV")]
        self.assertEqual(build.resolve_fuel(rows, {"B", "E"})[0], "PLUG_IN_HYBRID")

    def test_lpg_conversion_is_not_a_factory_variant(self):
        rows = [self.row("Benzine"), self.row("LPG")]
        self.assertEqual(build.resolve_fuel(rows, {"B"})[0], "PETROL")
        self.assertEqual(build.resolve_fuel(rows, {"B", "L"})[0], "LPG")

    def test_unknown_without_data(self):
        self.assertIsNone(build.resolve_fuel([], {"B", "E"})[0])


class NameRulesTest(unittest.TestCase):
    def test_markers(self):
        self.assertTrue(build.AUTO_MARKER.search("STARLET 1.3I AUT. E2"))
        self.assertTrue(build.AUTO_MARKER.search("COROLLA 1.6 LIFTBACK XLI ATM-U9"))
        self.assertFalse(build.AUTO_MARKER.search("COROLLA 1.3 3D HB XLI-E2"))
        self.assertFalse(build.AUTO_MARKER.search("AUTOBIANCHI"))
        self.assertTrue(build.AWD_MARKER.search("CELICA 2.0 GT-FOUR"))

    def test_model_matching_prefers_longest_and_respects_word_boundaries(self):
        m = build.Models("toyota")
        self.assertEqual(m.match("TOYOTA COROLLA VERSO")[0], "Corolla Verso")
        self.assertEqual(m.match("TOYOTA COROLLA")[0], "Corolla")
        self.assertEqual(m.match("COROLLA 1.3 3D HB XLI-E2")[0], "Corolla")
        self.assertEqual(m.match("TOYOTA YARIS CROSS")[0], "Yaris Cross")
        self.assertIsNone(m.match("TOYOTA TUNDRA")[0])          # US import: no model configured
        self.assertIsNone(m.match("DAIHATSU CHARADE")[0])       # rebadge registered under Toyota: ignored

    def test_lexus_designation(self):
        m = build.Models("lexus")
        self.assertEqual(m.match("LEXUS NX300H")[0], "NX")
        self.assertEqual(m.designate("NX300H"), "NX 300h")
        self.assertEqual(m.designate("NX450H+"), "NX 450h+")
        self.assertEqual(m.designate("RX 450HL"), "RX 450hl")


class YearsTest(unittest.TestCase):
    def test_thin_edge_years_are_trimmed(self):
        spans = build.trim_years({2005: 1, 2006: 300, 2007: 400, 2008: 250, 2012: 1})
        self.assertEqual(spans, [[2006, 2007, 2008]])

    def test_gaps_split_spans(self):
        spans = build.trim_years({2001: 50, 2002: 60, 2005: 40})
        self.assertEqual(spans, [[2001, 2002], [2005]])

    def test_small_variants_keep_their_years(self):
        self.assertEqual(build.trim_years({1995: 1, 1996: 2}), [[1995, 1996]])


class NumbersTest(unittest.TestCase):
    def test_ranges(self):
        self.assertEqual(build.num("1798", "cc", int), 1798)
        self.assertIsNone(build.num("17980", "cc", int))
        self.assertIsNone(build.num("", "kw"))
        self.assertEqual(build.num("4,5", "cons"), 4.5)

    def test_display_names(self):
        self.assertEqual(build.display_name("Corolla", 1798, "HYBRID"), "Corolla 1.8 Hybrid")
        self.assertEqual(build.display_name("bZ4X", 0, "ELECTRIC"), "bZ4X Electric")
        self.assertEqual(build.display_name("Avensis", 1998, "DIESEL"), "Avensis 2.0 Diesel")


class SearchWordsTest(unittest.TestCase):
    def test_compact_spellings(self):
        w = build_db.words("Toyota", "C-HR", "e:Ny1").split()
        self.assertIn("c-hr", w)
        self.assertIn("chr", w)
        self.assertIn("e:ny1", w)
        self.assertIn("eny1", w)


if __name__ == "__main__":
    unittest.main()
