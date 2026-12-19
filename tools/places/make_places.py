"""Makes app/src/main/assets/places.tsv: bus stops, metro, pharmacies, clinics and hospitals of Tashkent.

Source: OpenStreetMap through the Overpass API. (c) OpenStreetMap contributors, ODbL 1.0: the file is a database
made from theirs, so it stays under ODbL and the app shows the source and the date.

    python tools/places/make_places.py                     download and write the file
    python tools/places/make_places.py --input saved.json  use a saved Overpass answer instead

Format: "# <date> ..." first, then one place per line, tab separated: kind, lat, lon, name, other names (a|b|c),
and "road" when the point is where the bus halts, not where people wait.
"""
import argparse
import collections
import json
import math
import pathlib
import re
import sys
import urllib.parse
import urllib.request

BOX = "41.20,69.12,41.42,69.42"
QUERY = f"""[out:json][timeout:40];(
node["highway"="bus_stop"]({BOX});
nwr["public_transport"="platform"]["bus"="yes"]({BOX});
node["railway"="station"]["station"="subway"]({BOX});
node["railway"="subway_entrance"]({BOX});
nwr["amenity"~"^(pharmacy|clinic|hospital)$"]({BOX});
);out center tags;"""
SERVERS = [
    "https://overpass-api.de/api/interpreter",
    "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
    "https://overpass.private.coffee/api/interpreter",
]
OUT = pathlib.Path(__file__).resolve().parents[2] / "app/src/main/assets/places.tsv"

ROAD_POINT_M = 40  # a halt point on the road is dropped when a waiting point is this near
ENTRANCE_M = 500  # a metro entrance belongs to a station this near
NAME_KEYS = ["name:uz", "name", "name:en", "name:uz-Latn", "name:uz-Cyrl", "name:ru", "alt_name", "alt_name:uz",
             "alt_name:ru", "alt_name:en", "old_name", "old_name:uz", "old_name:ru", "short_name", "official_name"]

CYRILLIC = dict(zip("абвгдеёжзийклмнопрстуфхцчшщъыьэюяўқғҳ", [
    "a", "b", "v", "g", "d", "e", "yo", "j", "z", "i", "y", "k", "l", "m", "n", "o", "p", "r", "s", "t", "u", "f",
    "kh", "ts", "ch", "sh", "sh", "", "i", "", "e", "yu", "ya", "oʻ", "q", "gʻ", "h"]))

Entry = collections.namedtuple("Entry", "kind lat lon name others road", defaults=[False])


def has_cyrillic(text):
    return bool(re.search("[\u0400-\u04ff]", text))


def to_latin(text):
    """Cyrillic letters in Latin ones; an English voice may skip Cyrillic."""
    out = []
    for ch in text:
        latin = CYRILLIC.get(ch.lower())
        out.append(ch if latin is None else latin.capitalize() if ch.isupper() else latin)
    return "".join(out)


def clean(text):
    return re.sub(r"\s+", " ", text.replace("|", " ")).strip()


def names_of(tags):
    """(the name to say, every other name). The first is empty when the place has none."""
    found = []
    for key in NAME_KEYS:
        for part in tags.get(key, "").split(";"):
            part = clean(part)
            if part and part not in found:
                found.append(part)
    own = [clean(tags.get(k, "")) for k in ("name:uz", "name", "name:en", "name:ru")]
    spoken = next((n for n in own if n and not has_cyrillic(n)), None)
    if spoken is None:
        spoken = next((to_latin(n) for n in own if n), "")
    return spoken, [n for n in found if n != spoken]


def metres(a, b):
    (lat1, lon1), (lat2, lon2) = a, b
    x = math.radians(lon2 - lon1) * math.cos(math.radians((lat1 + lat2) / 2))
    return 6_371_000 * math.hypot(x, math.radians(lat2 - lat1))


def nearest(point, others, limit):
    """Index of the nearest of [others] within [limit] metres, or None."""
    best = min(range(len(others)), key=lambda i: metres(point, others[i]), default=None)
    return best if best is not None and metres(point, others[best]) <= limit else None


def point_of(element):
    at = element if "lat" in element else element.get("center")
    return (at["lat"], at["lon"]) if at else None


def entries_of(elements):
    places = [(point_of(e), e.get("tags", {})) for e in elements]
    places = [(p, t) for p, t in places if p]
    return bus_stops(places) + metro(places) + health(places)


def bus_stops(places):
    stops = [(p, t) for p, t in places if t.get("highway") == "bus_stop" or t.get("public_transport") == "platform"]
    road = [s for s in stops if s[1].get("public_transport") == "stop_position"]
    waiting = [[p, *names_of(t)] for p, t in stops if t.get("public_transport") != "stop_position"]
    points = [w[0] for w in waiting]
    alone = []
    for p, tags in road:
        name, others = names_of(tags)
        i = nearest(p, points, ROAD_POINT_M)
        if i is None:
            alone.append([p, name, others])
        elif name and not waiting[i][1]:
            waiting[i][1:] = [name, others]
    return [Entry("bus", *w[0], *w[1:]) for w in waiting] + [Entry("bus", *a[0], *a[1:], True) for a in alone]


def metro(places):
    stations = [(p, *names_of(t)) for p, t in places if t.get("railway") == "station" and t.get("station") == "subway"]
    entrances = [p for p, t in places if t.get("railway") == "subway_entrance"]
    out, reached = [], set()
    for p in entrances:
        i = nearest(p, [s[0] for s in stations], ENTRANCE_M)
        if i is not None:
            reached.add(i)
            out.append(Entry("metro", *p, stations[i][1], stations[i][2]))
    return out + [Entry("metro", *s[0], s[1], s[2]) for i, s in enumerate(stations) if i not in reached]


def health(places):
    return [Entry(t["amenity"], *p, *names_of(t)) for p, t in places if t.get("amenity") in ("pharmacy", "clinic", "hospital")]


def render(entries, date):
    lines = [f"# {date} © OpenStreetMap contributors, ODbL 1.0"]
    for e in sorted(entries, key=lambda e: (e.kind, e.lat, e.lon)):
        lines.append("\t".join([e.kind, f"{e.lat:.6f}", f"{e.lon:.6f}", e.name, "|".join(e.others), "road" if e.road else ""]).rstrip("\t"))
    return "\n".join(lines) + "\n"


def download():
    body = urllib.parse.urlencode({"data": QUERY}).encode()
    for url in SERVERS:
        try:
            request = urllib.request.Request(url, body, {"User-Agent": "make-places/1.0"})
            with urllib.request.urlopen(request, timeout=45) as answer:
                return json.load(answer)
        except (OSError, ValueError) as error:
            print(f"{url}: {error}", file=sys.stderr)
    sys.exit("No Overpass server answered. Try again later; the old file is unchanged.")


def main():
    args = argparse.ArgumentParser()
    args.add_argument("--input", type=pathlib.Path)
    args.add_argument("--output", type=pathlib.Path, default=OUT)
    args = args.parse_args()
    data = json.loads(args.input.read_text(encoding="utf8")) if args.input else download()
    entries = entries_of(data["elements"])
    counts = collections.Counter(e.kind for e in entries)
    # A server that answers with part of the data must not replace a good file.
    if any(counts[k] == 0 for k in ("bus", "metro", "pharmacy", "clinic", "hospital")):
        sys.exit(f"Incomplete answer {dict(counts)}; the old file is unchanged.")
    args.output.write_text(render(entries, data["osm3s"]["timestamp_osm_base"][:10]), encoding="utf8", newline="\n")
    print(dict(counts), "named:", dict(collections.Counter(e.kind for e in entries if e.name)),
          "on the road:", sum(e.road for e in entries), args.output)


if __name__ == "__main__":
    main()
