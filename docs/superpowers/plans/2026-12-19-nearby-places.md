# Nearby Places Implementation Plan

> **For agentic workers:** implemented inline in one session, task by task, tests first. No subagents.

**Goal:** Walk mode finds bus stops, metro, pharmacies, clinics and hospitals in Tashkent offline.

**Architecture:** A Python script turns OpenStreetMap data into one text asset. Pure Kotlin in `core/walk` parses it,
understands the query and ranks places. `WalkFragment.findPlaces` asks it before the online search.

**Tech Stack:** Python 3 standard library, Kotlin, JUnit 4.

**Spec:** [2026-12-19-nearby-places-design.md](../specs/2026-12-19-nearby-places-design.md)

## Global Constraints

- Search radius 20 km, same-name merge 300 m, road point dropped within 40 m, entrance named within 500 m.
- No new dependencies. Gradle with `--max-workers=1`.
- Existing uncommitted work in the tree is not touched. Nothing is committed or pushed until the user asks.

## Review Focus

1. Outside Tashkent: no local results, the old search is unchanged.
2. "Bus stop" contains "stop" and must not stop the screen.
3. Several unnamed pharmacies: "next" must reach the second one.
4. No openrouteservice key or no network: the user is still guided by direction.
5. A missing or damaged data file: no crash, online search as before.

### Task 1: Data file

**Files:** create `tools/places/make_places.py`, `tools/places/test_make_places.py`, `app/src/main/assets/places.tsv`.

- [x] Tests: Cyrillic to Latin, name choice, road point dropped next to a platform and kept alone, its name passed on,
  entrance named after its station, tabs and `|` removed from names.
- [x] Script: `python make_places.py [--input saved.json]`; downloads from Overpass when no input is given.
- [x] Generate the asset and compare its counts with the source.

### Task 2: Query and catalog

**Files:** create `core/walk/NearbyPlaces.kt`, test `core/walk/NearbyPlacesTest.kt`.

**Produces:**
- `enum class PlaceKind { BUS, METRO, PHARMACY, CLINIC, HOSPITAL }`
- `data class PlaceQuery(val kind: PlaceKind?, val nearest: Boolean, val words: List<String>)`, `PlaceQuery.of(text: String)`
- `class NearbyPlaces(val date: String, entries)`: `find(heard, here, lang): List<Place>`,
  `soundsLike(heard, here, lang): List<Place>`, `names(here, limit): List<String>`, `NearbyPlaces.parse(text: String)`

- [x] Tests for every rule in the spec, review focus 1, 3 and 5, and one test on the real asset.

### Task 3: Voice commands

**Files:** modify `core/walk/WalkCommands.kt`, test `core/walk/WalkBasicsTest.kt`.

- [x] "Nearest bus stop", "find the nearest pharmacy", "where is the nearest metro", "가까운 약국" parse to
  `WalkCommand.GoTo`. "Stop", "pharmacy" alone and "nearest chair" do not.

### Task 4: Walk screen and settings

**Files:** modify `walk/WalkFragment.kt`, `walk/WalkServices.kt` (loads the asset), `shell/SettingsFragment.kt`,
`settings_fragment.xml`, settings strings (en, ko), `README.md`.

- [x] `findPlaces` asks `NearbyPlaces` first, off the main thread; `source` may be null; `requestRoute` without a source
  guides by direction; "bus stop" on "Where to?" is a place; the recognizer leans towards nearby names.
- [x] Settings show the source and the date.
- [x] All JVM tests, debug build and lint pass. Device check still open: no phone was connected.
