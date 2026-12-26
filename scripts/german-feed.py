"""Publish three days of German lessons from Kaikki's English Wiktionary export."""
import datetime as dt
import hashlib
import json
import re
import sys
from pathlib import Path

ARTICLES = {"masculine": "der", "feminine": "die", "neuter": "das"}
CASES = ("nominative", "accusative", "dative", "genitive")
CONVERSATIONAL = re.compile(r"\b(?:ich|du|wir|ihr|heute|morgen|gestern|bitte)\b", re.I)


def declension(forms):
    result = []
    for number in ("singular", "plural"):
        for case in CASES:
            form = next((row["form"] for row in forms
                         if row.get("source") == "declension"
                         and {number, case} <= set(row.get("tags", []))
                         and row["form"].isalpha()), None)
            if not form:
                return None
            result.append(form)
    return result


def lesson(entry):
    word = entry.get("word", "")
    if not word.isalpha() or not 3 <= len(word) <= 23:
        return None
    forms = entry.get("forms", [])
    cases = declension(forms)
    if not cases:
        return None
    noun_in_context = re.compile(r"\b(?:" + "|".join(map(re.escape, set(cases))) + r")\b")
    plural = next((f["form"] for f in forms if f.get("tags") == ["plural"]
                   and f["form"].isalpha()), None)
    if not plural:
        return None
    genitive = next((f["form"] for f in forms if f.get("tags") == ["genitive"]
                     and f["form"].isalpha()), None)
    examples = []
    for sense in entry.get("senses", []):
        tags = set(sense.get("tags", []))
        genders = tags & ARTICLES.keys()
        if len(genders) != 1 or tags & {"obsolete", "offensive", "vulgar", "derogatory", "slang"}:
            continue
        gloss = next((g for g in sense.get("glosses", []) if 2 <= len(g) <= 80), "")
        for sample in sense.get("examples", []):
            example = sample.get("text", "")
            translation = sample.get("translation") or sample.get("english") or ""
            if (sample.get("type") == "example" and gloss and 8 <= len(example) <= 105
                    and 4 <= len(translation) <= 105 and noun_in_context.search(example)
                    and len(example.split()) >= 3 and example.rstrip().endswith((".", "!", "?"))):
                gender = next(iter(genders))
                grammar = f"{gloss} · {gender} noun · pl. die {plural}"
                if genitive:
                    grammar += f" · gen. {genitive}"
                card = [f"{ARTICLES[gender]} {word}", grammar, example, translation, word]
                rank = (not CONVERSATIONAL.search(example), len(example))
                examples.append((rank, card))
    if not examples:
        return None
    return min(examples, key=lambda item: item[0])[1], cases


def main():
    entries = {}
    with open(sys.argv[1], encoding="utf-8") as source:
        for line in source:
            entry = json.loads(line)
            if entry.get("lang_code") != "de" or entry.get("pos") != "noun":
                continue
            card = lesson(entry)
            if card:
                entries.setdefault(card[0][-1], card)
    # Stable ordering keeps overlapping publication windows consistent.
    pool = sorted(entries, key=lambda word: hashlib.sha256(word.encode()).digest())
    if len(pool) < 288:
        raise SystemExit(f"Only {len(pool)} complete entries; retaining the previous feed.")
    day = (dt.datetime.now(dt.timezone.utc).date() - dt.date(1970, 1, 1)).days
    first_slot = (day - 1) * 96
    lesson_path = Path(__file__).with_name("german-lessons.json")
    authored = json.loads(lesson_path.read_text(encoding="utf-8"))
    verbs = [lesson for lesson in authored if lesson[2][0][0] == "Präsens"]
    extras = [lesson for lesson in authored if lesson[2][0][0] != "Präsens"]
    cards, case_map, steps = [], {}, {}
    for slot in range(first_slot, first_slot + 288):
        # Four noun–verb pairs, then one adjective or adverb.
        block, position = divmod(slot, 9)
        if position == 8 or position % 2:
            lesson_index = block * 4 + position // 2
            selected = extras[block % len(extras)] if position == 8 else verbs[lesson_index % len(verbs)]
            word, description, examples = selected
            cards.append([word, description, examples[0][1], examples[0][2], word])
            steps[word] = examples
        else:
            card, forms = entries[pool[(block * 4 + position // 2) % len(pool)]]
            cards.append(card)
            case_map[card[-1]] = forms
    feed = {
        "firstSlot": first_slot // 2, "cards": cards[::2],
        "quarter": {"firstSlot": first_slot, "cards": cards,
                    "cases": case_map, "steps": steps},
    }
    payload = json.dumps(feed, ensure_ascii=False, separators=(",", ":"))
    if len(payload.encode("utf-8")) > 128 * 1024:
        # Retain today's and tomorrow's complete lessons before older case data.
        for card in cards[:96]:
            case_map.pop(card[-1], None)
        payload = json.dumps(feed, ensure_ascii=False, separators=(",", ":"))
    if len(payload.encode("utf-8")) > 128 * 1024:
        raise SystemExit("Vocabulary payload exceeds the Android download limit.")
    with open(sys.argv[2], "w", encoding="utf-8") as target:
        target.write(payload)
    print(f"Published 288 quarter-hour slots from {len(pool)} German nouns and {len(steps)} authored lessons.")


if __name__ == "__main__":
    main()
