# Official bus routes: design

The user asked for this on 2026-12-19 as the step after nearby places, and left small decisions to the builder.

## Why

The hackathon judges use of open data. The state portal's dataset `1-003-0013` (Ministry of Transport, updated
2026-10-28) has 164 Tashkent routes with both ends, distance, hours for weekdays, Saturday and Sunday, and the interval.
A blind passenger cannot read the number on a bus or the timetable at a stop.

## What the user gets

- By voice on any screen, offline: "when does bus 12 run", "last bus 12", "first bus 12", "how often is bus 12",
  "where does bus 12 go", "12번 버스". The answer is for today in Tashkent time and says when the bus has not started yet
  or has finished.
- "Which bus is this?" (or the button on the Read text screen): the camera looks for the route number and says the bus
  with its two ends.
- Settings name the source, the dataset and its date, as the portal requires.

## Approaches

1. **The file inside the app (chosen).** Works offline and in the demo; a script updates it.
2. Asking the portal each time. Needs the network, and the portal would be a point of failure at a bus stop.

## Rules

- No promise about where a bus is: the dataset has no live positions. "Next bus" is answered with the interval and that
  sentence.
- Number from the camera: a line that is only a route number, or a number followed by a word of that route's name. The
  number must be in the dataset, be read in two of three reads, and not be part of a longer number just read.
- The user is told that a number can be misread and to ask the driver too.
- The English column of the dataset is said, with two corrections listed in the script: metro "Friendship" is Dostlik and
  metro "Kuylyuk" is Quruvchilar in the Uzbek and Russian columns. The Uzbek name is kept for matching.

## Not in this version

Stops along a route (not in the dataset), live positions, tickets and prices.
