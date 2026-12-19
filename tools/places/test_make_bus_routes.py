import unittest

import make_bus_routes as m


def route(number="12", name="Koylik Dehkan Bazaar – Kushbegi District", week="5:15-22:56", interval="11-13"):
    return {"Yonalishraqami": number, "Yonalishnomi": name, "Ishtartibiishkuni": week, "Ishtartibishanba": "6:00-22:24 ",
            "Ishtartibiyakshanba": "06:00-22:13", "Ortachaoraliqinterval": interval}


class MakeBusRoutes(unittest.TestCase):
    def test_a_row(self):
        line = m.row(route(), {"Yonalishnomi": " Qo‘yliq dehqon bozori  -  Qushbegi mavzesi "})
        self.assertEqual("12\tKoylik Dehkan Bazaar\tKushbegi District\tQo‘yliq dehqon bozori - Qushbegi mavzesi"
                         "\t05:15-22:56\t06:00-22:24\t06:00-22:13\t11-13", line)

    def test_uzbek_names_keep_their_two_ends_apart(self):
        for name, expected in (
            ("Yunusobod mavzesi 9-daha- Mashinasozlar metrosi", "Yunusobod mavzesi 9-daha - Mashinasozlar metrosi"),
            (" Chorsu metrosi  -  Farhod bozori   -", "Chorsu metrosi - Farhod bozori"),
            (" Ibn Sino 1-mavzesi    Yunusobod mavzesi 17-daha", "Ibn Sino 1-mavzesi - Yunusobod mavzesi 17-daha"),
            ("INDEX savdo majmuasi Bobur maydoni", "INDEX savdo majmuasi Bobur maydoni"),
        ):
            self.assertEqual(expected, m.uzbek_name(name))

    def test_the_cyrillic_t_becomes_latin(self):
        self.assertTrue(m.row(route(number="13Т"), {"Yonalishnomi": ""}).startswith("13T\t"))

    def test_wrong_english_station_names_are_corrected(self):
        self.assertEqual(("Dostlik Metro Station", "Quruvchilar Metro Station"),
                         m.ends('"Friendship" Metro Station – "Kuylyuk" Metro Station'))
        self.assertEqual(("Paxtakor Metro Station", "Sohibkor"), m.ends('"Paxtakor" Metro Station – Sohibkor'))

    def test_rows_that_cannot_be_read_are_left_out(self):
        for bad in (route(number="Spark"), route(name="One end"), route(week="all day"), route(week="5:15-25:00"), route(interval="")):
            self.assertIsNone(m.row(bad, {"Yonalishnomi": ""}))

    def test_sorted_by_number_with_the_date_first(self):
        text, bad = m.render([route("100"), route("9"), route("x")], [], "2026-10-28")
        self.assertEqual(["#", "9", "100"], [line.split()[0] for line in text.splitlines()])
        self.assertEqual(1, len(bad))


if __name__ == "__main__":
    unittest.main()
