# Getting a real AI model into Nakshatra

## The honest state of things

Out of the box, **there is no language model in this app.** Readings and chat replies are
assembled by `TemplateNarrator` — string templates filled with real, correctly computed chart
facts. That means:

- Everything it says is accurate to your chart, and it can never hallucinate a planet.
- It reads mechanically, and it cannot hold a conversation.
- Greetings are handled by a keyword list in `AstroChatEngine`. That is a stopgap, not AI.

Installing a model replaces the writing layer. The astrology stays exactly the same — it is
still computed by `BuiltInEphemerisProvider` and the Vedic engine — but the *prose* becomes
genuinely generated, and small talk stops needing a keyword list.

You do **not** need to train anything. There are two routes.

---

## Route A — use a ready-made model (15 minutes, recommended)

No GPU, no training. You are downloading a model Google already converted.

1. Open <https://huggingface.co/litert-community/Gemma3-1B-IT> and sign in.
2. Accept the Gemma licence when prompted (one click, free).
3. In **Files**, download the `.task` file — roughly **550 MB**.
4. Put it on the phone. Either copy it over USB, or:

   ```bash
   adb push Gemma3-1B-IT_multi-prefill-seq_q4_ekv2048.task /sdcard/Download/
   ```

5. In Nakshatra, open the **AI Model** tab → **Import a .task model file** → pick it from
   Downloads.
6. Tap **Test model**. If you get a couple of sentences back, it works.

The status pill flips from `TEMPLATES` to `MODEL ACTIVE`, and the chat header changes from
"Chart engine" to "On-device model".

### Will it run on your phone?

Your device has **8 GB RAM**, so Gemma 3 1B (needs ~3 GB) is comfortable. The screen warns
with a `TOO BIG` badge before you install anything that will not fit.

Expect **2–6 seconds** per reply on a mid-range phone. First load is slower.

---

## Route B — fine-tune your own (Kaggle, ~1 hour)

Do this when Route A works and you want the model to match the app's house style — shorter
answers, no invented placements, correct hedging.

Notebook: **`ml/nakshatra_finetune_kaggle.ipynb`**

### Steps

1. Go to <https://kaggle.com> → **Create** → **New Notebook**.
2. **File → Import Notebook** → upload `ml/nakshatra_finetune_kaggle.ipynb`.
3. Right sidebar → **Session options → Accelerator → GPU T4 x2**.
4. Gemma is gated, so add your Hugging Face token:
   - Get one at <https://huggingface.co/settings/tokens> (read access is enough).
   - In the notebook: **Add-ons → Secrets → Add secret**, name it exactly `HF_TOKEN`.
   - Accept the Gemma licence at <https://huggingface.co/google/gemma-3-1b-it>.
5. **Run All**. Roughly 25–40 minutes.
6. Download `nakshatra_jyotish_1b.task` from the **Output** panel on the right.
7. Import it into the app exactly as in Route A.

### What the notebook actually does

| Section | Purpose |
|---|---|
| 2 | Generates 6,000 training examples in the app's exact prompt format |
| — | Asserts no target mentions a planet its prompt never listed |
| 3–5 | LoRA fine-tune of Gemma 3 1B in 4-bit |
| 6 | Measures **grounding failures**, not just loss |
| 7–8 | Merges the adapter and converts to a `.task` bundle |

Section 6 is the one that matters. It generates on held-out prompts and counts how often the
model names a graha that was never supplied. Loss going down tells you very little; that
number tells you whether the model can be trusted.

### If the conversion step (section 8) fails

It is the most fragile cell — `ai-edge-torch` is version-sensitive. The merged model from
section 7 is still a valid artifact. Download it and either convert locally, or just fall
back to Route A. Nothing else in the notebook depends on section 8 succeeding.

---

## Removing a model

**AI Model → Remove.** The app returns to templates immediately. Nothing else is affected —
your charts, profiles and readings are untouched.
