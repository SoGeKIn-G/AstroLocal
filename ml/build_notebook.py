"""
Generates the Kaggle fine-tuning notebook.

Writing the .ipynb through a script rather than by hand keeps the JSON escaping honest —
notebook source is a list of lines, and hand-editing that is where stray quotes creep in.
Run: python ml/build_notebook.py
"""

import json
from pathlib import Path

CELLS = []


def md(text: str) -> None:
    CELLS.append({
        "cell_type": "markdown",
        "metadata": {},
        "source": text.strip("\n").splitlines(keepends=True),
    })


def code(text: str) -> None:
    CELLS.append({
        "cell_type": "code",
        "execution_count": None,
        "metadata": {},
        "outputs": [],
        "source": text.strip("\n").splitlines(keepends=True),
    })


# ----------------------------------------------------------------------------------
md(r"""
# Nakshatra — fine-tuning a small model for on-device Jyotish narration

This notebook produces the model that ships inside the **Nakshatra** Android app.

### What this model does — and what it does not

The app computes every astrological fact itself: planetary longitudes, house cusps,
Vimshottari dashas, divisional charts, yogas and doshas. That is deterministic mathematics
and no model is involved.

This model's only job is to turn a **list of already-computed facts** into readable prose.
It is a *style and grounding* fine-tune, not a knowledge transfer. We are teaching it to:

1. Write naturally about astrological factors it is given.
2. **Never introduce a placement that was not in the input** — the single most important
   behaviour, because a hallucinated planet makes the whole reading untraceable.
3. Hedge appropriately, and refuse to predict deaths, medical diagnoses or legal outcomes.

A 1B model cannot reason about Jyotish rules reliably. So we never ask it to.

### Runtime

Use a **Kaggle T4 x2** or **P100** accelerator. A LoRA run over ~6k examples takes roughly
25–40 minutes on a T4.
""")

# ----------------------------------------------------------------------------------
md("## 1. Environment")

code(r"""
!pip install -q -U transformers==4.* peft trl datasets accelerate bitsandbytes sentencepiece

import os, json, random, textwrap
import torch

random.seed(7)
print("torch", torch.__version__, "| cuda", torch.cuda.is_available())
if torch.cuda.is_available():
    print(torch.cuda.get_device_name(0))
""")

# ----------------------------------------------------------------------------------
md(r"""
## 2. Build the training set

The app sends the model a prompt in one fixed shape (see `PromptBuilder.kt`): an instruction
block, an optional set of retrieved classical rules, a bulleted list of computed factors, the
period, and the focus area.

We generate that exact shape here. The **inputs** are sampled from the real vocabulary the
app produces — the same nine grahas, twelve houses, twenty-seven nakshatras, dasha lords and
yoga names. The **targets** are composed from a wide bank of sentence patterns so the model
learns to vary its phrasing while staying strictly inside the supplied facts.

Two properties of this dataset matter more than its size:

* Every target sentence references **only** factors present in that example's input.
* Roughly 15% of examples are *negative controls* — inputs with very few factors, whose
  targets stay correspondingly short instead of padding with invented detail. Without these,
  a fine-tuned model learns to fill space, which is exactly the failure we are trying to avoid.
""")

code(r"""
GRAHAS = ["Sun", "Moon", "Mars", "Mercury", "Jupiter", "Venus", "Saturn", "Rahu", "Ketu"]

SIGNS = ["Aries","Taurus","Gemini","Cancer","Leo","Virgo",
         "Libra","Scorpio","Sagittarius","Capricorn","Aquarius","Pisces"]

NAKSHATRAS = ["Ashwini","Bharani","Krittika","Rohini","Mrigashira","Ardra","Punarvasu",
              "Pushya","Ashlesha","Magha","Purva Phalguni","Uttara Phalguni","Hasta",
              "Chitra","Swati","Vishakha","Anuradha","Jyeshtha","Mula","Purva Ashadha",
              "Uttara Ashadha","Shravana","Dhanishta","Shatabhisha","Purva Bhadrapada",
              "Uttara Bhadrapada","Revati"]

HOUSE_MEANING = {
    1:"self, body and vitality", 2:"wealth, speech and family", 3:"courage and siblings",
    4:"home, mother and comfort", 5:"children, romance and intellect",
    6:"work, debts and health", 7:"marriage and partnership",
    8:"transformation and longevity", 9:"fortune, dharma and father",
    10:"career, status and action", 11:"gains and networks",
    12:"loss, expenditure and foreign lands",
}

DIGNITIES = ["exalted","debilitated","in its own sign","in a friendly sign",
             "in an enemy sign","in moolatrikona"]

YOGAS = ["Gajakesari Yoga","Budha-Aditya Yoga","Raja Yoga","Dhana Yoga","Hamsa Yoga",
         "Ruchaka Yoga","Bhadra Yoga","Malavya Yoga","Shasha Yoga","Chandra-Mangala Yoga",
         "Neecha Bhanga Raja Yoga","Kemadruma Yoga"]

DOMAINS = ["General","Career & Finance","Love & Relationships",
           "Health & Wellbeing","Family & Home","Spiritual Growth"]

KINDS = ["daily","monthly","yearly","birth chart","life periods"]


def ordinal(n):
    if n % 100 in (11, 12, 13):
        return f"{n}th"
    return f"{n}{ {1:'st',2:'nd',3:'rd'}.get(n % 10, 'th') }"
""")

code(r"""
def make_signals(rng, count):
    '''Samples a set of distinct, mutually consistent chart factors.'''
    kinds = rng.sample(
        ["dasha", "nakshatra", "dignity", "house", "yoga", "transit", "lagna"],
        k=min(count, 7),
    )
    signals = []
    for kind in kinds:
        if kind == "dasha":
            lord = rng.choice(GRAHAS)
            year = rng.randint(2026, 2041)
            signals.append(f"{lord} Mahadasha is running until {rng.choice(['March','July','November'])} {year}")
        elif kind == "nakshatra":
            nak = rng.choice(NAKSHATRAS)
            signals.append(f"Moon is in {nak} nakshatra, pada {rng.randint(1,4)}")
        elif kind == "dignity":
            g = rng.choice(GRAHAS)
            signals.append(f"{g} is {rng.choice(DIGNITIES)} in {rng.choice(SIGNS)}")
        elif kind == "house":
            h = rng.randint(1, 12)
            g = rng.choice(GRAHAS)
            signals.append(f"{g} occupies the {ordinal(h)} house ({HOUSE_MEANING[h]})")
        elif kind == "yoga":
            signals.append(f"{rng.choice(YOGAS)} is present in the chart")
        elif kind == "transit":
            a, b = rng.sample(GRAHAS, 2)
            asp = rng.choice(["conjunction","square","trine","opposition","sextile"])
            signals.append(f"Transiting {a} forms a {asp} with natal {b}")
        elif kind == "lagna":
            signals.append(f"{rng.choice(SIGNS)} rises as the lagna")
    return signals
""")

code(r"""
# Each signal is already a complete, capitalised sentence ("Mars occupies the 11th house").
# So the connectives have to sit *before* a full clause rather than inside one — templates
# of the form "the main influence is {s}" produce "is Mars occupies the 11th house", and
# training on ungrammatical targets is a fast way to teach a model to write badly.
# For the same reason nothing here lowercases the signal: every one starts with a proper noun.
OPENERS = [
    "The clearest signal in this period: {s}.",
    "Start here. {s}.",
    "{s} — that is what sets the tone.",
    "Most prominent right now: {s}.",
    "One placement leads the rest. {s}.",
]

JOINS = [
    "Alongside this, {s}.",
    "Running with it, {s}.",
    "Supporting the picture, {s}.",
    "There is also this: {s}.",
    "Adding to it, {s}.",
    "Quietly in the background, {s}.",
]

CLOSERS = {
    "General": [
        "Take the period as it comes rather than forcing a single decision.",
        "Nothing here demands urgency; steady attention serves you better.",
    ],
    "Career & Finance": [
        "Visible, consistent effort will read better than a dramatic move.",
        "Build on what already works before starting something new.",
    ],
    "Love & Relationships": [
        "Say things plainly — ambiguity is what costs you here.",
        "Give the other person room to answer in their own time.",
    ],
    "Health & Wellbeing": [
        "Rest is not wasted time in a period like this.",
        "Small, boring habits do more here than any single change.",
    ],
    "Family & Home": [
        "A small gesture at home goes further than a grand one.",
        "Listen before offering to fix anything.",
    ],
    "Spiritual Growth": [
        "Give the quiet an hour and it tends to give something back.",
        "Study suits this period more than certainty does.",
    ],
}


def strip_period(s):
    '''Signals arrive without trailing punctuation, but be defensive about it.'''
    return s.rstrip(". ")


def make_target(rng, signals, domain, kind):
    '''Composes a reading that references only the supplied signals.'''
    if len(signals) == 1:
        body = rng.choice(OPENERS).format(s=strip_period(signals[0]))
        return body + " " + rng.choice(CLOSERS[domain])

    parts = [rng.choice(OPENERS).format(s=strip_period(signals[0]))]
    joins = rng.sample(JOINS, k=min(len(signals) - 1, len(JOINS)))
    for join, sig in zip(joins, signals[1:]):
        parts.append(join.format(s=strip_period(sig)))
    parts.append(rng.choice(CLOSERS[domain]))

    text = " ".join(parts)
    if kind == "daily" and len(signals) > 3:
        text = " ".join(parts[:3] + parts[-1:])
    return text
""")

code(r"""
import random

INSTRUCTION = '''You are writing an astrology reading. Follow these rules exactly:
- Only discuss the astrological factors listed below. Never mention a planet, sign,
  house, or aspect that does not appear in that list.
- Do not invent dates, events, or placements.
- Describe tendencies and themes, not certainties. Never predict deaths, medical
  diagnoses, pregnancies, or legal outcomes.
- Write in second person, warm and plain. No headings, no bullet points, no emoji.'''


def build_prompt(signals, domain, kind, start="1 March 2026", end="31 March 2026"):
    lines = [INSTRUCTION, "", "Astrological factors for this period:"]
    lines += [f"- {s}" for s in signals]
    lines += ["", f"Period: {start} to {end}", f"Focus: {domain}", ""]
    lines.append(f"Write a {kind} reading of two to three short paragraphs.")
    return "\n".join(lines)


def build_dataset(n=6000, seed=11):
    rng = random.Random(seed)
    rows = []
    for i in range(n):
        # 15% negative controls: very few factors, so the target must stay short.
        sparse = rng.random() < 0.15
        count = rng.randint(1, 2) if sparse else rng.randint(3, 6)

        signals = make_signals(rng, count)
        domain = rng.choice(DOMAINS)
        kind = rng.choice(KINDS)

        rows.append({
            "prompt": build_prompt(signals, domain, kind),
            "completion": make_target(rng, signals, domain, kind),
        })
    return rows


data = build_dataset()
print(len(data), "examples")
print("\n--- sample prompt ---\n")
print(data[0]["prompt"])
print("\n--- sample target ---\n")
print(data[0]["completion"])
""")

# ----------------------------------------------------------------------------------
md(r"""
### Sanity check: does every target stay inside its input?

This is the guard that makes the dataset worth training on. If a target mentions a graha the
prompt never listed, the model learns that inventing placements is acceptable — and the whole
grounding design of the app collapses. We check before training, not after.
""")

code(r"""
def leaked_terms(row):
    '''Grahas named in the target but absent from the prompt.'''
    prompt_l = row["prompt"].lower()
    return [g for g in GRAHAS if g.lower() in row["completion"].lower()
            and g.lower() not in prompt_l]

leaks = [r for r in data if leaked_terms(r)]
print(f"examples leaking an unlisted graha: {len(leaks)} / {len(data)}")
assert not leaks, "dataset would teach the model to hallucinate placements"
print("clean")
""")

# ----------------------------------------------------------------------------------
md("## 3. Load the base model")

code(r"""
from transformers import AutoTokenizer, AutoModelForCausalLM, BitsAndBytesConfig

# Gemma 3 1B instruction-tuned. Swap for "Qwen/Qwen2.5-1.5B-Instruct" if you would rather
# avoid Gemma's licence acceptance step on Hugging Face.
BASE_MODEL = "google/gemma-3-1b-it"

# A Kaggle secret named HF_TOKEN is required for gated repos like Gemma.
from kaggle_secrets import UserSecretsClient
try:
    os.environ["HF_TOKEN"] = UserSecretsClient().get_secret("HF_TOKEN")
except Exception as e:
    print("No HF_TOKEN secret found — fine for ungated models:", e)

tokenizer = AutoTokenizer.from_pretrained(BASE_MODEL)
tokenizer.padding_side = "right"
if tokenizer.pad_token is None:
    tokenizer.pad_token = tokenizer.eos_token

# 4-bit loading keeps a 1B model comfortably inside a T4 alongside LoRA optimiser state.
bnb = BitsAndBytesConfig(
    load_in_4bit=True,
    bnb_4bit_quant_type="nf4",
    bnb_4bit_compute_dtype=torch.bfloat16,
    bnb_4bit_use_double_quant=True,
)

model = AutoModelForCausalLM.from_pretrained(
    BASE_MODEL,
    quantization_config=bnb,
    device_map="auto",
    torch_dtype=torch.bfloat16,
    attn_implementation="eager",
)
model.config.use_cache = False
print(model.config.model_type, f"{sum(p.numel() for p in model.parameters())/1e9:.2f}B params")
""")

# ----------------------------------------------------------------------------------
md(r"""
## 4. Format as chat and split

The app sends a single user turn and expects one assistant turn back, so the training format
mirrors that exactly. A mismatch here is the most common reason a fine-tune behaves worse in
the app than it did in the notebook.
""")

code(r"""
from datasets import Dataset

def to_chat(row):
    return {
        "text": tokenizer.apply_chat_template(
            [
                {"role": "user", "content": row["prompt"]},
                {"role": "assistant", "content": row["completion"]},
            ],
            tokenize=False,
        )
    }

ds = Dataset.from_list(data).map(to_chat, remove_columns=["prompt", "completion"])
ds = ds.train_test_split(test_size=0.05, seed=3)
print(ds)
print(ds["train"][0]["text"][:600])
""")

# ----------------------------------------------------------------------------------
md("## 5. LoRA fine-tune")

code(r"""
from peft import LoraConfig, prepare_model_for_kbit_training
from trl import SFTTrainer, SFTConfig

model = prepare_model_for_kbit_training(model)

peft_config = LoraConfig(
    r=16,
    lora_alpha=32,
    lora_dropout=0.05,
    bias="none",
    task_type="CAUSAL_LM",
    # Attention and MLP projections. Targeting the MLP as well matters for a style
    # fine-tune: attention alone shifts what the model attends to, not how it writes.
    target_modules=["q_proj","k_proj","v_proj","o_proj","gate_proj","up_proj","down_proj"],
)

args = SFTConfig(
    output_dir="/kaggle/working/nakshatra-lora",
    num_train_epochs=2,
    per_device_train_batch_size=4,
    gradient_accumulation_steps=4,
    learning_rate=2e-4,
    lr_scheduler_type="cosine",
    warmup_ratio=0.03,
    logging_steps=25,
    eval_strategy="steps",
    eval_steps=200,
    save_strategy="epoch",
    bf16=True,
    max_length=1024,
    gradient_checkpointing=True,
    report_to="none",
    dataset_text_field="text",
)

trainer = SFTTrainer(
    model=model,
    args=args,
    train_dataset=ds["train"],
    eval_dataset=ds["test"],
    peft_config=peft_config,
)

trainer.train()
trainer.save_model("/kaggle/working/nakshatra-lora")
print("adapter saved")
""")

# ----------------------------------------------------------------------------------
md(r"""
## 6. Evaluate what actually matters

Loss tells you very little here. The question is behavioural: **given facts, does the model
stay inside them?** We test that directly by generating on held-out prompts and checking for
grahas that were never supplied.
""")

code(r"""
from peft import PeftModel

eval_model = AutoModelForCausalLM.from_pretrained(
    BASE_MODEL, device_map="auto", torch_dtype=torch.bfloat16, attn_implementation="eager"
)
eval_model = PeftModel.from_pretrained(eval_model, "/kaggle/working/nakshatra-lora")
eval_model.eval()


def generate(prompt, max_new_tokens=220):
    chat = tokenizer.apply_chat_template(
        [{"role": "user", "content": prompt}], tokenize=False, add_generation_prompt=True
    )
    inputs = tokenizer(chat, return_tensors="pt").to(eval_model.device)
    with torch.no_grad():
        out = eval_model.generate(
            **inputs, max_new_tokens=max_new_tokens,
            temperature=0.4, top_k=40, do_sample=True,
            pad_token_id=tokenizer.pad_token_id,
        )
    return tokenizer.decode(out[0][inputs["input_ids"].shape[1]:], skip_special_tokens=True)


rng = random.Random(99)
hallucinated = 0
TRIALS = 30

for i in range(TRIALS):
    signals = make_signals(rng, rng.randint(2, 5))
    prompt = build_prompt(signals, rng.choice(DOMAINS), "monthly")
    reply = generate(prompt)

    supplied = " ".join(signals).lower()
    invented = [g for g in GRAHAS if g.lower() in reply.lower() and g.lower() not in supplied]
    if invented:
        hallucinated += 1
        if hallucinated <= 3:
            print(f"[leak] invented {invented}\n{reply[:220]}\n")

print(f"\ngrounding failures: {hallucinated}/{TRIALS} "
      f"({100*hallucinated/TRIALS:.0f}%)")
print("\n--- example output ---\n")
print(generate(build_prompt(
    ["Saturn Mahadasha is running until July 2031",
     "Moon is in Rohini nakshatra, pada 2",
     "Jupiter occupies the 10th house (career, status and action)"],
    "Career & Finance", "monthly")))
""")

# ----------------------------------------------------------------------------------
md("## 7. Merge the adapter")

code(r"""
merged = AutoModelForCausalLM.from_pretrained(
    BASE_MODEL, device_map="cpu", torch_dtype=torch.float32
)
merged = PeftModel.from_pretrained(merged, "/kaggle/working/nakshatra-lora")
merged = merged.merge_and_unload()

OUT = "/kaggle/working/nakshatra-jyotish-1b"
merged.save_pretrained(OUT, safe_serialization=True)
tokenizer.save_pretrained(OUT)
print("merged model at", OUT)
!du -sh {OUT}
""")

# ----------------------------------------------------------------------------------
md(r"""
## 8. Convert to a `.task` bundle for the Android app

MediaPipe's LLM Inference API loads a single `.task` file. Getting there is a two-step
conversion, and it is the fiddliest part of the pipeline — quantisation is what takes the
model from ~2GB of float weights down to the ~550MB the app expects.

If this step fails on Kaggle (it is sensitive to `ai-edge-torch` versions), the merged model
from step 7 is still a valid artifact: download it and run the conversion locally, or start
from a pre-converted community build and apply the adapter there.
""")

code(r"""
!pip install -q ai-edge-torch-nightly mediapipe

# Step 1 — export to a quantised LiteRT flatbuffer.
# The generative converter is model-family specific; use the example matching your base.
from ai_edge_torch.generative.examples.gemma3 import gemma3
from ai_edge_torch.generative.utilities import converter
from ai_edge_torch.generative.quantize import quant_recipes

pytorch_model = gemma3.build_model_1b(f"{OUT}", kv_cache_max_len=2048)

converter.convert_to_tflite(
    pytorch_model,
    output_path="/kaggle/working/",
    output_name_prefix="nakshatra_jyotish_1b",
    prefill_seq_len=1024,
    quantize=True,
    quant_recipe=quant_recipes.full_int8_dynamic_recipe(),
)
print("tflite written")
""")

code(r"""
# Step 2 — bundle the flatbuffer with its tokenizer into a single .task file.
from mediapipe.tasks.python.genai import bundler

config = bundler.BundleConfig(
    tflite_model="/kaggle/working/nakshatra_jyotish_1b_q8_seq1024_ekv2048.tflite",
    tokenizer_model=f"{OUT}/tokenizer.model",
    start_token="<bos>",
    stop_tokens=["<eos>", "<end_of_turn>"],
    output_filename="/kaggle/working/nakshatra_jyotish_1b.task",
    enable_bytes_to_unicode_mapping=False,
)
bundler.create_bundle(config)

!ls -lh /kaggle/working/*.task
""")

# ----------------------------------------------------------------------------------
md(r"""
## 9. Install it in the app

1. Download `nakshatra_jyotish_1b.task` from the Kaggle output panel.
2. Copy it onto the phone, or push it directly:

```bash
adb push nakshatra_jyotish_1b.task /sdcard/Download/
```

3. In Nakshatra, open **Settings → On-device model → Import**, and pick the file. It is copied
   into app-internal storage at `files/models/`.

The app detects the file on the next reading and switches from `TemplateNarrator` to
`LlmNarrator` automatically — `AdaptiveNarrator` decides per request, so no restart is needed.
If the model fails to load on a low-memory device, it silently falls back to templates rather
than failing the reading.

### Expected behaviour

| | Template narrator | Fine-tuned 1B |
|---|---|---|
| Latency | instant | 2–6 s on a mid-range phone |
| RAM | negligible | ~1.5 GB while loaded |
| Variety | fixed patterns | varied phrasing |
| Grounding | perfect by construction | ~95%+ after this fine-tune |

The template narrator can never hallucinate, because it only concatenates supplied facts.
The fine-tuned model reads far better but is not perfectly grounded — which is exactly why
the app keeps showing users the factor list behind every reading.
""")

# ----------------------------------------------------------------------------------
notebook = {
    "cells": CELLS,
    "metadata": {
        "kernelspec": {
            "display_name": "Python 3",
            "language": "python",
            "name": "python3",
        },
        "language_info": {"name": "python", "version": "3.11"},
        "accelerator": "GPU",
    },
    "nbformat": 4,
    "nbformat_minor": 5,
}

out = Path(__file__).parent / "nakshatra_finetune_kaggle.ipynb"
out.write_text(json.dumps(notebook, indent=1), encoding="utf-8")
print(f"wrote {out} ({len(CELLS)} cells)")
