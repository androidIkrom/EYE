"""Makes app/src/main/assets/bus_routes.tsv from the state open data portal.

Source: data.egov.uz, dataset 1-003-0013, Ministry of Transport of Uzbekistan. The portal asks for a link to it
wherever its data is used: https://data.egov.uz/eng/data/610246512a2e256d868e82a6

    python tools/places/make_bus_routes.py

Format: "# <date> ..." first, then one route per line, tab separated: number, one end, other end, Uzbek name,
weekday, Saturday, Sunday, interval in minutes.
"""
import json
import pathlib
import re
import sys
import urllib.request

DATASET = "610246512a2e256d868e82a6"
FILE = "https://data.egov.uz/apiData/MainData/GetByFile?id={id}&fileType=1&tableType=2&lang={lang}"
ABOUT = "https://data.egov.uz/apiClient/Main/GetById?id={id}&lang=1"
UZBEK, ENGLISH = 1, 4
OUT = pathlib.Path(__file__).resolve().parents[2] / "app/src/main/assets/bus_routes.tsv"

# Wrong in the portal's English column; the Uzbek and Russian columns have the real names of these metro stations.
CORRECTIONS = {
    '"Friendship" Metro Station': "Dostlik Metro Station",
    '"Kuylyuk" Metro Station': "Quruvchilar Metro Station",
}
HOURS = re.compile(r"(\d{1,2}):(\d\d)-(\d{1,2}):(\d\d)")


def clean(text):
    return re.sub(r"\s+", " ", text).strip()


def ends(name):
    """The two ends of an English route name; None when it does not have two."""
    for wrong, right in CORRECTIONS.items():
        name = name.replace(wrong, right)
    parts = [clean(p.replace('"', "")) for p in name.split(" – ")]
    return tuple(parts) if len(parts) == 2 and all(parts) else None


def uzbek_name(name):
    """Both ends with " - " between them, where the source shows where one ends: a dash or a wide gap (a third has neither)."""
    return clean(re.sub(r"\s+-+\s*|\s*-+\s+|\s{3,}", " - ", name.strip()).strip(" -"))


def hours(text):
    m = HOURS.fullmatch(clean(text))
    if not m:
        return None
    h1, m1, h2, m2 = map(int, m.groups())
    if h1 > 23 or h2 > 23 or m1 > 59 or m2 > 59:
        return None
    return f"{h1:02}:{m1:02}-{h2:02}:{m2:02}"


def row(english, uzbek):
    """One line of the file, or None with a route that cannot be told apart or timed."""
    number = clean(english["Yonalishraqami"]).upper().replace("Т", "T")  # Cyrillic T in the data
    both = ends(english["Yonalishnomi"])
    times = [hours(english[k]) for k in ("Ishtartibiishkuni", "Ishtartibishanba", "Ishtartibiyakshanba")]
    interval = clean(english["Ortachaoraliqinterval"])
    if not (re.fullmatch(r"\d{1,3}T?", number) and both and all(times) and re.fullmatch(r"\d+(-\d+)?", interval)):
        return None
    return "\t".join([number, *both, uzbek_name(uzbek["Yonalishnomi"]), *times, interval])


def render(english, uzbek, date):
    names = {clean(r["Yonalishraqami"]): r for r in uzbek}
    rows, bad = [], []
    for r in english:
        line = row(r, names.get(clean(r["Yonalishraqami"]), {"Yonalishnomi": ""}))
        (rows if line else bad).append(line or r)
    rows.sort(key=lambda s: (int(re.match(r"\d+", s).group()), s))
    return "\n".join([f"# {date} data.egov.uz 1-003-0013, Ministry of Transport of Uzbekistan"] + rows) + "\n", bad


def get(url):
    request = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0 make-bus-routes/1.0"})
    with urllib.request.urlopen(request, timeout=30) as answer:
        return json.load(answer)


def main():
    english = get(FILE.format(id=DATASET, lang=ENGLISH))
    uzbek = get(FILE.format(id=DATASET, lang=UZBEK))
    date = get(ABOUT.format(id=DATASET))["result"]["updateDate"][:10]
    text, bad = render(english, uzbek, date)
    for r in bad:
        print("left out:", json.dumps(r, ensure_ascii=True), file=sys.stderr)
    # Another dataset of the portal was once replaced by a single unrelated row.
    if len(bad) * 10 > len(english) or len(english) < 100:
        sys.exit(f"{len(english)} rows, {len(bad)} unreadable: not the routes; the old file is unchanged.")
    OUT.write_text(text, encoding="utf8", newline="\n")
    print(len(english) - len(bad), "routes,", date, OUT)


if __name__ == "__main__":
    main()
