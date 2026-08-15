# Choosing and wiring an ephemeris

Nothing in this project computes planetary positions yet. `UnimplementedEphemerisProvider`
throws on every call, deliberately — a chart that is silently wrong is worse than no chart.

This is the one decision that should be made consciously rather than by default, because it
has a licensing consequence that reaches the whole app.

## The licensing fork

**Swiss Ephemeris** is the industry standard. Essentially every serious astrology
application uses it, its accuracy is far beyond what astrology needs, and it covers
6000 BCE – 17000 CE. It is dual-licensed:

- **AGPL v3** — free, but the obligation is viral. Distributing an app that links it means
  the *whole app* must be released under AGPL or a compatible licence, source included.
  For a Play Store app this means publishing the source.
- **Swiss Ephemeris Professional Edition** — a paid commercial licence from Astrodienst,
  purchased per developer/product with a signed contract. This is the route for a
  closed-source commercial app.

There is no third option that lets closed-source ship Swiss Ephemeris for free. The Java
port by Thomas Mack (`de.thmac.swisseph`) carries the same terms as the C original.

### If AGPL is unacceptable and paying isn't either

Implement `EphemerisProvider` against a permissively licensed source instead:

- **VSOP87** — analytical planetary theory, public domain. Accuracy ~1 arcsecond for the
  planets over the modern era. Ports exist under MIT/BSD.
- **Moshier ephemeris** — public domain, ~1 arcsecond, includes lunar theory (ELP2000).

Astrology reads positions to about an arcminute at best, so either is *astrologically*
indistinguishable from Swiss Ephemeris. The real cost is engineering: you also have to
implement house cusps, ayanamsa, and the lunar nodes yourself, all of which Swiss Ephemeris
gives you for free — and each is a place to introduce a subtle error.

## Why the interface exists

`EphemerisProvider` in `:core:ephemeris` is the only place in the codebase that knows which
library computes positions. `:core:vedic`, `:core:western`, `:core:llm`, `:core:data`, and
`:app` all depend on the interface, never on an implementation.

That means the licence decision can be deferred until launch is in sight, and reversed later
without touching interpretation logic or UI.

The provider is chosen in exactly one place: `AppModule.provideEphemerisProvider()`.

## Wiring the Java Swiss Ephemeris port

1. Add the dependency (the port is not on Maven Central; vendor the jar into `libs/` or
   publish it to a local repository).
2. Bundle the `.se1` data files in `app/src/main/assets/ephe/`. The full set is ~90MB;
   `sepl_18.se1`, `semo_18.se1`, and `seas_18.se1` cover 1800–2400 CE in about 10MB, which
   is enough for any living person's chart.
3. Copy the assets to internal storage on first run — the native/Java code needs a real
   filesystem path, and Android assets are inside the APK rather than on disk.
4. Implement `EphemerisProvider`, calling `swe_set_ephe_path` with that directory.

### Things that will bite

- **Sidereal mode**: call `swe_set_sid_mode` before position calls, and return longitudes
  with the ayanamsa already applied. The interface contract requires it, so that callers
  can never apply the offset twice.
- **Delta T**: Swiss Ephemeris expects Ephemeris Time. Pass `swe_deltat` corrected Julian
  Days, not raw UT. `JulianDay.deltaTSeconds` exists for providers that need it manually.
- **High latitudes**: Placidus and Koch are undefined inside the polar circles. Throw
  `HouseCalculationException` there — `ChartCalculator` already falls back to whole-sign.
- **Ketu**: Swiss Ephemeris returns only the north node. Ketu is always exactly 180° from
  Rahu; compute it rather than looking for a separate body constant.

## Validation is not optional

Before any interpretation is built on top of a provider, verify it against a reference
implementation — [astro.com](https://www.astro.com/horoscope) extended chart selection, or
Jagannatha Hora for Vedic work. Test at minimum:

- A known chart, positions to within an arcminute
- A birth during a DST transition
- A southern-hemisphere birth (house order reverses in some systems)
- A pre-1970 birth (historical timezone offsets differ from today's)
- A high-latitude birth (the Placidus fallback path)

Wrong-by-a-degree is invisible in the UI and corrupts every reading built on it.
