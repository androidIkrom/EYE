"""python -m unittest discover tools/places"""
import unittest

import make_places as m


def node(lat, lon, **tags):
    return {"lat": lat, "lon": lon, "tags": {k.replace("__", ":"): v for k, v in tags.items()}}


class MakePlaces(unittest.TestCase):
    def test_cyrillic_is_written_in_latin(self):
        self.assertEqual("Abdulla Nabiev", m.to_latin("Абдулла Набиев"))
        self.assertEqual("Toʻqimachi", m.to_latin("Тўқимачи"))

    def test_the_uzbek_latin_name_is_said(self):
        name, others = m.names_of({"name": "Рынок", "name:uz": "Bozor", "name:ru": "Рынок", "alt_name": "A;B"})
        self.assertEqual("Bozor", name)
        self.assertEqual(["Рынок", "A", "B"], others)

    def test_a_cyrillic_only_name_is_transliterated_and_kept(self):
        self.assertEqual(("Tabletka", ["Таблетка"]), m.names_of({"name": "Таблетка"}))
        self.assertEqual(("", []), m.names_of({}))

    def test_separators_never_reach_the_file(self):
        self.assertEqual("a b c", m.names_of({"name": "a|b\tc"})[0])

    def test_the_road_point_gives_way_to_the_waiting_point(self):
        road = node(41.3000, 69.2000, highway="bus_stop", public_transport="stop_position", name="Bozor")
        near = node(41.3001, 69.2001, highway="bus_stop", public_transport="platform")
        stops = m.entries_of([road, near])
        self.assertEqual([("bus", 41.3001, "Bozor")], [(s.kind, s.lat, s.name) for s in stops])

    def test_a_road_point_alone_is_kept(self):
        road = node(41.3000, 69.2000, highway="bus_stop", public_transport="stop_position", name="Bozor")
        far = node(41.3010, 69.2000, highway="bus_stop", public_transport="platform")
        self.assertEqual([("", False), ("Bozor", True)], [(s.name, s.road) for s in m.entries_of([road, far])])

    def test_an_entrance_is_called_after_its_station(self):
        station = node(41.3000, 69.2000, railway="station", station="subway", name="Chorsu")
        lonely = node(41.4000, 69.3000, railway="station", station="subway", name="Yunusobod")
        entrance = node(41.3010, 69.2000, railway="subway_entrance", name="2")
        found = m.entries_of([station, lonely, entrance])
        self.assertEqual([(41.301, "Chorsu"), (41.4, "Yunusobod")], [(e.lat, e.name) for e in found])

    def test_a_building_has_its_centre(self):
        way = {"center": {"lat": 41.3, "lon": 69.2}, "tags": {"amenity": "hospital"}}
        self.assertEqual([("hospital", 41.3, 69.2, "", [], False)], [tuple(e) for e in m.entries_of([way])])

    def test_the_file_format(self):
        text = m.render([m.Entry("bus", 41.3, 69.2, "Bozor", ["Рынок", "X"])], "2026-12-19")
        self.assertEqual("# 2026-12-19 © OpenStreetMap contributors, ODbL 1.0\nbus\t41.300000\t69.200000\tBozor\tРынок|X\n", text)
        road = m.render([m.Entry("bus", 41.3, 69.2, "", [], True)], "2026-12-19").splitlines()[1]
        self.assertEqual("bus\t41.300000\t69.200000\t\t\troad", road)


if __name__ == "__main__":
    unittest.main()
