"""Run with: python3 -m unittest, in this folder. Needs no database."""
import unittest
import uuid
from datetime import datetime

from import_old_app import id_of, mark_of, minute_of, name_key, names_of, phone_of, times_of


class ConversionTests(unittest.TestCase):
    def test_phones(self):
        for raw in ("01012345678", "010 1234 5678", "+201012345678", "00201012345678", "201012345678", "٠١٠١٢٣٤٥٦٧٨"):
            self.assertEqual("+201012345678", phone_of(raw), raw)
        for raw in (None, "", "123", "0101234567", "teacher1"):
            self.assertIsNone(phone_of(raw), raw)

    def test_times(self):
        for raw, minute in {"17:00": 1020, "17:00:00": 1020, "5:30 PM": 1050, "05:30pm": 1050, "12:00 AM": 0, "12:15 pm": 735, "٥:٠٠ م": 1020, "٩:٠٠ ص": 540, "24:00": 1440}.items():
            self.assertEqual(minute, minute_of(raw), raw)
        for raw in (None, "", "25:00", "13:00 PM", "soon"):
            self.assertIsNone(minute_of(raw), raw)
        self.assertEqual((1020, 90, False), times_of("17:00", "18:30"))
        self.assertEqual((1380, 60, False), times_of("23:00", "00:00"))
        self.assertEqual((1020, 60, True), times_of("17:00", "16:00"))
        self.assertIsNone(times_of("?", "16:00"))

    def test_marks(self):
        self.assertEqual((9, True), mark_of(18.0, 20))
        self.assertEqual((9, False), mark_of(17.0, 20))
        self.assertEqual((10, False), mark_of(25.0, 20))
        self.assertEqual((None, True), mark_of(None, 20))
        self.assertEqual((None, False), mark_of(5.0, 0))

    def test_names(self):
        self.assertEqual(("Ahmed", "Ali Hassan"), names_of("  Ahmed  Ali Hassan "))
        self.assertEqual(name_key("أحمد علي"), name_key("احمد  على"))

    def test_ids(self):
        early, late = id_of("user", "b", datetime(2025, 1, 1)), id_of("user", "a", datetime(2026, 1, 1))
        self.assertLess(early, late)
        self.assertEqual(7, uuid.UUID(early).version)
        self.assertEqual(uuid.RFC_4122, uuid.UUID(early).variant)
        self.assertEqual(early, id_of("user", "b", datetime(2025, 1, 1)))


if __name__ == "__main__":
    unittest.main()
