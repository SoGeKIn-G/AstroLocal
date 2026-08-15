# Offline place and timezone data

Birth details are the most personal data this app holds. Sending them to a geocoding API
would undercut the entire reason for running the model locally, so place lookup is offline.

## Why this is harder than it looks

The ascendant advances one degree roughly every four minutes. A one-hour timezone error
moves it about 15 degrees — half a sign — which changes the house of nearly every planet.
Historical offsets are the usual culprit:

- India used +05:30 from 1955, but had Calcutta (+05:53:20) and Bombay (+04:51) local
  times before that.
- The US had no uniform DST rule until 1966; individual counties chose.
- The USSR's 1930 "decree time" shifted many zones permanently by an hour.
- Many countries changed DST rules in the 2000s and again in the 2010s.

`java.time` with the IANA tz database handles all of these correctly — *provided* the
correct IANA zone id is stored, not a fixed UTC offset. This is why `ProfileEntity` stores
`zoneId` plus local wall-clock time rather than an instant.

Note `minSdk` is 26, so `java.time` is available natively and no desugaring is needed.

## Building the place index

Source: [GeoNames](https://download.geonames.org/export/dump/) — Creative Commons
Attribution, commercially usable with attribution.

- `cities15000.zip` — ~25k cities above 15,000 population, a few MB. Good enough for most
  users and small enough to bundle.
- `cities500.zip` — ~200k places, noticeably larger; better coverage of rural births.
- `allCountries.zip` — everything, far too large to bundle.

Each row already carries latitude, longitude, population, country code, and **timezone id**,
so no separate timezone shapefile lookup is needed for named places.

Recommended: preprocess into a prebuilt SQLite database at build time (name, ascii name,
alternate names, lat, lon, country, admin1, timezone, population), ship it in assets, and
open it read-only. Order search results by population so "Springfield" returns the large one
first.

Implement `PlaceResolver` in `:core:data` against that database.

## Coordinates without a named place

If the user drops a pin rather than picking a city, `PlaceResolver.zoneAt` needs a
coordinate-to-timezone lookup. Options:

- Nearest city in the index — trivial, and wrong near borders.
- A simplified timezone boundary polygon set (e.g. `timezone-boundary-builder`, ODbL) —
  correct, tens of MB.

Nearest-city is a reasonable start; the error only matters within a few km of a zone border.

## Attribution

GeoNames requires visible attribution. Add it to the app's about/licences screen before
release.
