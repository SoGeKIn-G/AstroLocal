# AstroLocal

An Android astrology app covering both Vedic (Jyotish) and Western (tropical) systems, with
the language model running **entirely on-device**. No birth data leaves the phone.

## What this app does and does not claim

Astrology predictions have no verifiable ground truth, so no model — local or otherwise —
can be objectively "more accurate" at telling the future. What *can* be made rigorously
correct is the mathematics: planetary positions, house cusps, dasha boundaries, transit
timing. That is real astronomy and it is either right or wrong.

So the app is built as two layers that are deliberately not blended:

**Layer 1 — deterministic calculation.** Pure math, no ML. Testable against reference
implementations. This is where "correct" means something.

**Layer 2 — narrative generation.** An on-device LLM turns Layer 1's structured output into
readable text. Its job is phrasing and synthesis, not deciding what will happen. It is given
finished conclusions and forbidden from introducing placements of its own, because a 1–4B
model asked to reason about astrological rules will confidently invent them.

`AstroSignal` is the contract between the two. Every sentence the app generates should trace
back to one, and the UI shows users the signals behind each reading.

## Module layout

```
:core:model       Domain types — Chart, Body, Dasha, AstroSignal.   Pure JVM, no deps
:core:ephemeris   EphemerisProvider interface + ChartCalculator.    Pure JVM
:core:vedic       Nakshatras, Vimshottari dashas.                   Pure JVM
:core:western     Aspects, transits, transit signal ranking.        Pure JVM
:core:data        Room, profiles, cached readings, place lookup.    Android
:core:llm         LanguageModel, PromptBuilder, narrators, RAG.     Android
:app              Compose UI, navigation, Hilt wiring.              Android
```

The four calculation modules are plain JVM libraries on purpose: their tests run on the
desktop JVM in milliseconds, with no emulator, which matters because they are the modules
that need the most testing.

## Current state

The scaffold builds and its tests pass. What is real versus stubbed:

| Working | Stubbed |
|---|---|
| Domain model, zodiac/nakshatra math | Ephemeris provider — throws by design |
| Vimshottari dasha timeline (tested) | Place/timezone lookup |
| Aspect detection, applying/separating (tested) | On-device LLM (template narrator stands in) |
| Prompt construction and grounding (tested) | Rule corpus for RAG |
| Room schema, Hilt graph, Compose shell | Chart wheel renders empty |

`UnimplementedEphemerisProvider` throws on every call rather than returning plausible
numbers. See [docs/ephemeris.md](docs/ephemeris.md) — that decision has a licensing
dimension worth reading before picking a library.

## Build

Requires JDK 21 and the Android SDK (platform 37, build-tools 37).

```bash
./gradlew build          # everything
./gradlew test           # JVM tests across the calculation modules
./gradlew :app:assembleDebug
```

Note the project targets Java 17 bytecode while compiling on JDK 21, and AGP 9 supplies
Kotlin support built in — no `kotlin-android` plugin is applied to the Android modules.

## Build order

1. **Calculation only.** Wire a real ephemeris; validate Vedic and Western charts against
   astro.com before building anything on top. Users judge the app on whether the chart is
   right.
2. **Template interpretation.** `TemplateNarrator` already does this. Proves the signal
   pipeline independently of model quality.
3. **On-device LLM for one reading type.** Swap `LlmNarrator` in for the daily reading;
   measure latency and memory on a real mid-range device, not an emulator.
4. **Remaining reading types.** Dasha timeline, compatibility, muhurta. Build out the rule
   corpus and RAG grounding.
5. **Polish.** Offline geodata correctness, performance across device tiers.

## Docs

- [docs/ephemeris.md](docs/ephemeris.md) — choosing a provider, and the AGPL question
- [docs/geodata.md](docs/geodata.md) — offline place and historical timezone data
