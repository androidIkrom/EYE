# Navigation ready to use: entry on Home, its own start page, controls on the way

Date: 2026-12-20. Builds on `2026-10-04-go-progress-design.md` and `2026-12-19-nearby-places-design.md`.

## Intent

The guidance itself existed (routes from openrouteservice, turns, rerouting, beacon without a network, questions by
voice), but only a voice command reached it: the card on Home was switched off, "Where to?" was an empty page with a
text box, and on the way the only button was Stop. A blind walker who is not understood by the recognizer in a noisy
street had no other way to ask. Now everything has a button as well as a sentence.

## What there is

1. **Home**: the "Go somewhere" card is back.
2. **"Where to?"**: the search box and microphone; big buttons for home, the nearest bus stop, metro, pharmacy, clinic
   and hospital; "Where am I" and "Save this place"; the saved places and the last five destinations with their
   distance. Touch and hold (a named action in TalkBack) deletes one, after a question. Back from results returns here.
   With no home saved, the list has a button that saves where the walker stands as home.
3. **On the way**: the arrow card also shows the time left and the time of arrival; buttons for how far, which way,
   repeat, the whole route, where am I, and the minute update on or off.
4. **The whole route**: "Read the whole route" says the turns still ahead, six at most.
5. **Vibration**: one long pulse at a left turn, two at a right one. One short pulse when the phone comes to point along
   the way (within 15° after having been 40° off), so the direction can be found by turning, without listening.
6. **Street names** in the Uzbek turns, when the map has them in Latin letters.

## What was not ready and is fixed

- The screen went dark in walk mode after the phone's own timeout, and camera and guidance stopped with it.
- A place was saved, and a route started, from the last known position, which can be hours old. Both wait for a fix made
  now; a route falls back to the old one after 20 s and says the signal is weak.
- With location switched off in the phone the app waited without end. It says so and opens the setting.
- No fix after 20 s: says so and what to do, three times at most.
- A route that failed for want of a network left the walker on the beacon to the end. It is asked for again each minute,
  silently, and the way is said when it comes.
- The phone changing to its dark theme made the screen anew as plain walk mode, and the route was gone without a word.
  The place is kept and the route goes on.
- After a new route nothing was said but "finding a new one". The next turn follows now.
- The route credit was spoken at every start, before the first turn. It is spoken once, and is always on the screen.

## Approaches

- **Extend walk mode's Go step (chosen).** The warnings, the route and the questions live there and must run together.
- A fragment of its own: would need a second owner for the camera, or navigation without obstacle warnings.
- Hand over to Google Maps or Yandex: no obstacle warnings, no Uzbek voice, and the walker leaves the app.

## Not in scope

Guidance with the screen off (the camera is needed), public transport routing (no open timetable of stops), crossings and
traffic lights on the map (incomplete data).
