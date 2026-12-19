# Nearby places in Tashkent: design

Approved in conversation on 2026-12-19.

## Why

A blind user in Tashkent asks for the nearest bus stop, metro, pharmacy, clinic or hospital and walks there. Walk
mode already searches places, confirms by voice and guides. It knows no Tashkent places: its known names are Korean,
and every search needs the network.

## What the user gets

- "Nearest bus stop", "nearest metro", "nearest pharmacy", "nearest clinic", "nearest hospital", in English or Korean,
  from any screen. Uzbek type words (bekat, dorixona, shifoxona) are understood when typed.
- The answer is the name, the type and the distance. "Yes" starts, "next" reads the following one, as today.
- Places are also found by name, typed or spoken. Latin, Cyrillic and apostrophe variants are the same name.
- A place without a name is called by its type: "pharmacy, 120 metres".
- Points of one name and type within 300 m are read once.
- Finding works offline. The walking route still needs the network; without it the user is guided by direction.
- Nothing found here: the online search runs as before.
- Settings show "© OpenStreetMap contributors" and the date of the data.

## Approaches

1. **OpenStreetMap file inside the app (chosen).** Free, offline, open data. Coverage is incomplete; ODbL attribution.
2. Yandex Places API. From $2000 a year, results may not be stored or reordered, needs the network.
3. 2GIS API. One-month demo key with 1000 requests, then paid, needs the network.

## Data

`app/src/main/assets/places.tsv`, made by `tools/places/make_places.py` from Overpass, box 41.20,69.12 to 41.42,69.42.
First line `# <date> © OpenStreetMap contributors, ODbL 1.0`. Then one place per line, tab separated:
`kind`, `lat`, `lon`, `name` (may be empty), `other names` joined with `|`. Kinds: `bus`, `metro`, `pharmacy`, `clinic`,
`hospital`.

Calls made here, not by the user:

- The spoken name is always in Latin letters, because an English or Korean voice may skip Cyrillic. Cyrillic-only
  names are transliterated; the original stays among the other names.
- OSM marks many stops twice: where people wait and where the bus halts on the road. The road point is dropped when a
  waiting point is within 40 m, so a blind user is not led onto the road. It stays when it is the only point, marked
  `road` in a sixth column, and the app says "The map marks it on the road. Stay on the sidewalk." near it and on arrival.
- Metro entrances are used rather than station centres, named after the nearest station within 500 m.
- Only places within 20 km count, so nothing changes for users outside Tashkent.
- "Nearest" waits for a position measured now: from the last known one it named a stop 8 km away (emulator test).

## Not in this version

Bus arrival times, opening hours, a map screen, an Uzbek voice, and the 164 official routes (data.egov.uz 1-003-0013),
which come next. No promise that a pharmacy is open.
