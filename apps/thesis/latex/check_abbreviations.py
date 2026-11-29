"""Checks the abbreviations of the thesis against chapter/abbreviations.tex.

Usage (from apps/thesis/latex):  python3 check_abbreviations.py

The thesis uses plain abbreviations instead of \\ac{},
so nothing enforces that an abbreviation is introduced in full before it is
used. This script reports
  1. listed abbreviations whose first use in the main text comes without the
     long form (the long form has to appear before it or right next to it),
  2. listed abbreviations that never occur (they would still be printed),
  3. abbreviation-like words (two or more capitals) that are not listed.
The abstracts are checked on their own, since each has to stand alone. The
figures (figures/*.tex) count for 2. and 3. but not for 1.: a label in a
diagram cannot carry the long form, so the list of abbreviations explains it.
Exit code 1 if 1. or 2. finds something; 3. is only a hint, because it also
finds names such as NRW or ResQue.
"""
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
CHAPTERS = ["1_Introduction", "2_Foundations", "3_RelatedWork", "4_Concept",
            "5_Implementation", "6_UserStudy", "7_Discussion", "8_Conclusion",
            "appendix"]
# Capitalized words that are names or product parts, not abbreviations.
NOT_ABBREVIATIONS = {
    "ARAG", "BY", "CC", "DB", "GL", "GNU", "ID", "ISO", "K20", "NRW", "NVIDIA",
    "OR", "RTX", "SA", "SMART", "TU", "P1", "P2", "P3", "P4", "P5",
    "C1", "C2", "C3", "C4", "C5", "C6", "C7", "C8",
    "R1", "R2", "R3", "R4", "R5", "R6", "R7", "DE", "EN", "AI", "II",
    "GET", "POST", "P18",  # HTTP methods and a Wikidata property in the figures
}
# German long forms, accepted in the German abstract.
GERMAN_LONG = {"POI": "Sehenswürdigkeit"}
# Long forms that are matched loosely: an abbreviation counts as introduced if
# its long form, its plural or a hyphen/space variant appears.
WINDOW = 120  # characters around the first use in which the long form may stand


def strip_latex(text: str) -> str:
    text = re.sub(r"(?<!\\)%.*", "", text)                      # comments
    text = re.sub(r"\\(?:label|ref|Cref|cref|Crefrange|input|include|"
                  r"includegraphics|url|href|bibliography\w*|cite\w*)"
                  r"(?:\[[^\]]*\])*\{[^}]*\}(?:\{[^}]*\})?", " ", text)
    text = re.sub(r"\\texttt\{[^}]*\}", " ", text)                # tags, paths
    text = re.sub(r"\$[^$]*\$", " ", text)                       # inline math
    text = re.sub(r"\\begin\{(equation|minted)\}.*?\\end\{\1\}", " ", text, flags=re.S)
    text = re.sub(r"\\[a-zA-Z]+\*?", " ", text)                  # remaining commands
    return text


def load_list():
    src = (HERE / "chapter" / "abbreviations.tex").read_text(encoding="utf-8")
    return [(s, l) for _, s, l in re.findall(r"\\acro\{([^}]*)\}\[([^\]]*)\]\{([^}]*)\}", src)]


def long_pattern(long: str) -> re.Pattern:
    # every word may carry a plural s ("points of interest", "interfaces")
    words = [re.escape(w) + r"s?" for w in re.split(r"[\s-]+", long)]
    return re.compile(r"[\s-]+".join(words), re.I)


def short_pattern(short: str) -> re.Pattern:
    return re.compile(r"(?<![A-Za-z])" + re.escape(short) + r"(?:s|\d)?(?![A-Za-z])")


def check_introduced(text: str, short: str, long: str):
    """Returns None if fine, 'unused' or the context of an unexplained first use."""
    m = short_pattern(short).search(text)
    if not m:
        return "unused"
    lp = long_pattern(long)
    before = lp.search(text, 0, m.start())
    near = lp.search(text, max(0, m.start() - WINDOW), m.end() + WINDOW)
    if before or near:
        return None
    a = max(0, m.start() - 60)
    return " ".join(text[a:m.end() + 60].split())


def main() -> int:
    abbreviations = load_list()
    listed = {s for s, _ in abbreviations}
    problems = 0

    main_text = "\n".join(strip_latex((HERE / "chapter" / f"{c}.tex").read_text(encoding="utf-8"))
                          for c in CHAPTERS)
    figure_text = "\n".join(strip_latex(f.read_text(encoding="utf-8").replace("\\\\", " "))
                            for f in sorted((HERE / "figures").glob("*.tex")))
    abstract = (HERE / "chapter" / "abstract.tex").read_text(encoding="utf-8")
    abstract_en, _, abstract_de = abstract.partition("otherlanguage")
    texts = {"main text": main_text,
             "English abstract": strip_latex(abstract_en),
             "German abstract": strip_latex(abstract_de)}

    print("1. First use without long form")
    for name, text in texts.items():
        for short, long in abbreviations:
            if name == "German abstract" and short in GERMAN_LONG:
                long = GERMAN_LONG[short]
            result = check_introduced(text, short, long)
            if result and result != "unused":
                problems += 1
                print(f"   [{name}] {short} ({long}): ...{result}...")
    print("2. Listed but never used in the main text or the figures")
    all_text = main_text + "\n" + figure_text
    for short, long in abbreviations:
        if check_introduced(all_text, short, long) == "unused":
            problems += 1
            print(f"   {short} ({long})")
    print("3. Not listed (hint only)")
    found = set(re.findall(r"(?<![A-Za-z])([A-Z][A-Z0-9]+)s?(?![A-Za-z])", all_text))
    for word in sorted(found - listed - NOT_ABBREVIATIONS):
        if any(word.startswith(s) and word[len(s):].isdigit() for s in listed):
            continue  # SQ1, SQ2
        if re.fullmatch(r"Q\d+", word):
            continue  # Wikidata ids
        m = re.search(r"(?<![A-Za-z])" + word + r"(?![A-Za-z])", all_text)
        a = max(0, m.start() - 40)
        print(f"   {word}: ...{' '.join(all_text[a:m.end() + 40].split())}...")
    print("OK" if problems == 0 else f"{problems} problem(s)")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
