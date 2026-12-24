#!/usr/bin/env python3
# SPDX-License-Identifier: AGPL-3.0-or-later
"""Fills in the translated names of app/src/main/res/raw/cities.txt.

The cities, their English and French names, countries and time zones stay as they are in the file. For the other
languages, a name comes from the first of these that has one:
  1. city_names_fixes.txt, next to this script, for the few names that are wrong elsewhere
  2. Unicode CLDR, checked by linguists, but limited to the cities that name a time zone
  3. Wikidata, when GeoNames knows its English name: other articles are about a district or an old city
  4. GeoNames
Without any, the app shows the English name.

Usage: pip install opencc-python-reimplemented tzdata, then tools/city_names.py CACHE_FOLDER
The folder keeps the downloads, about 250 MB. Delete it to get the latest data.
"""
import collections
import datetime
import hashlib
import io
import json
import pathlib
import re
import sys
import unicodedata
import urllib.parse
import urllib.request
import zipfile
from concurrent.futures import ThreadPoolExecutor
from zoneinfo import ZoneInfo

import opencc

# For each language: where to look, from the best to the last resort.
Source = collections.namedtuple("Source", "cldr wikidata geonames")
LANGUAGES = {
    "de": Source("de", ["de"], ["de"]),
    "es": Source("es", ["es"], ["es"]),
    # "pt" is Brazilian in CLDR, but European in Wikidata and GeoNames.
    "pt-PT": Source("pt-PT", ["pt"], ["pt-PT", "pt"]),
    "pt-BR": Source("pt", ["pt-br", "pt"], ["pt-BR", "pt"]),
    "it": Source("it", ["it"], ["it"]),
    "pl": Source("pl", ["pl"], ["pl"]),
    "ru": Source("ru", ["ru"], ["ru"]),
    # Simplified characters.
    "zh": Source("zh-Hans", ["zh-hans", "zh-cn", "zh"], ["zh-Hans", "zh-CN", "zh"]),
    "ja": Source("ja", ["ja"], ["ja"]),
    "ar": Source("ar", ["ar"], ["ar"]),
    "hi": Source("hi", ["hi"], ["hi"]),
}
SCRIPTS = {
    "ru": r"[\u0400-\u04ff]", "zh": r"[\u3400-\u9fff]", "ja": r"[\u3040-\u30ff\u3400-\u9fff]",
    "ar": r"[\u0600-\u06ff]", "hi": r"[\u0900-\u097f]",
}
GEONAMES = "https://download.geonames.org/export/dump/"
CLDR = "https://raw.githubusercontent.com/unicode-org/cldr-json/main/cldr-json/cldr-dates-full/main/"

ROOT = pathlib.Path(__file__).resolve().parent
CITIES = ROOT.parent / "app/src/main/res/raw/cities.txt"
FIXES = ROOT / "city_names_fixes.txt"
to_simplified = opencc.OpenCC("t2s").convert


def download(url, path, data=None):
    if not path.exists():
        headers = {"User-Agent": "city-names/1.0", "Accept": "application/sparql-results+json, */*"}
        with urllib.request.urlopen(urllib.request.Request(url, data, headers), timeout=100) as answer:
            content = answer.read()
        path.write_bytes(content)
    return path


def rows(path):
    """The rows of the only table of a GeoNames archive."""
    with zipfile.ZipFile(path) as archive, archive.open(path.stem + ".txt") as file:
        for line in io.TextIOWrapper(file, "utf8"):
            yield line.rstrip("\n").split("\t")


def offsets(zone):
    """Two zones with the same ones are close enough: names differ between versions of the time zones."""
    days = [datetime.datetime(2026, month, 1, tzinfo=datetime.timezone.utc) for month in (1, 7)]
    return [day.astimezone(ZoneInfo(zone)).utcoffset() for day in days]


def plain(name):
    """Lowercase letters without accents, to compare names."""
    return "".join(letter for letter in unicodedata.normalize("NFD", name.lower()) if letter.isalnum())


def base(name):
    """Davao and Davao City are the same city."""
    return plain(name).removesuffix("city")


def read_geonames(cache, cities):
    """The GeoNames id of each city. By id: all the names, starting with ours, those by language, the Wikidata id."""
    places, by_name = {}, collections.defaultdict(set)
    for row in rows(download(GEONAMES + "cities500.zip", cache / "cities500.zip")):
        places[row[0]] = row
        for rank, name in [(0, row[1]), (0, row[2])] + [(1, other) for other in row[3].split(",")]:
            by_name[name.lower(), row[8]].add((rank, row[0]))
    wanted = {name for source in LANGUAGES.values() for name in source.geonames}
    names, wikidata = collections.defaultdict(dict), {}
    for row in rows(download(GEONAMES + "alternateNamesV2.zip", cache / "alternateNamesV2.zip")):
        _, place, language, name, preferred, short, colloquial, historic = row[:8]
        if place not in places or colloquial or historic:
            continue
        if language == "wkdt":
            wikidata[place] = name
        elif language == "en":
            by_name[name.lower(), places[place][8]].add((0 if preferred else 1, place))
        elif language in wanted and (language not in names[place] or preferred):
            names[place][language] = name

    ids, all_names = {}, {}
    for city in cities:
        # The time zone tells apart the cities of the same name.
        found = [(offsets(places[place][17]) != offsets(city["zone"]), rank, -int(places[place][14]), place)
                 for rank, place in by_name[city["en"].lower(), city["country"]]]
        if found:
            place = ids[city["id"]] = min(found)[-1]
            others = [*places[place][1:3], *places[place][3].split(",")]
            all_names[place] = [base(name) for name in [city["en"], *others] if name]
    return ids, all_names, names, wikidata


def read_wikidata(cache, ids, known, english):
    """The names by GeoNames id and language. Only from the articles that have one of the [english] names."""
    languages = sorted({"en"} | {name for source in LANGUAGES.values() for name in source.wikidata})

    def ask(places):
        links = " ".join(f'(wd:{known[place]} "{place}")' for place in places if place in known)
        numbers = " ".join(f'"{place}"' for place in places)
        query = f"""SELECT ?place ?city ?links ?name WHERE {{
            {{ VALUES (?city ?place) {{ {links} }} }} UNION {{ VALUES ?place {{ {numbers} }} ?city wdt:P1566 ?place }}
            ?city wikibase:sitelinks ?links; rdfs:label ?name.
            FILTER(LANG(?name) IN ({", ".join(f'"{language}"' for language in languages)}))
        }}"""
        data = urllib.parse.urlencode({"query": query}).encode()
        file = cache / f"wikidata-{hashlib.sha256(data).hexdigest()[:16]}.json"
        path = download("https://query.wikidata.org/sparql", file, data)
        return json.loads(path.read_text())["results"]["bindings"]

    places = sorted(ids.values())
    parts = [places[start:start + 100] for start in range(0, len(places), 100)]
    with ThreadPoolExecutor(3) as pool:
        answers = [row for part in pool.map(ask, parts) for row in part]
    articles = collections.defaultdict(lambda: ({}, 0))
    for row in answers:
        key = row["place"]["value"], row["city"]["value"]
        found, _ = articles[key]
        found[row["name"]["xml:lang"]] = row["name"]["value"]
        articles[key] = found, int(row["links"]["value"])
    best = {}
    for (place, _), (found, links) in articles.items():
        name = base(found.get("en", "").split(",")[0])
        if name in english[place]:
            # The most translated article is the city itself, rather than its district or its town hall.
            order = name == english[place][0], links
            best[place] = max(best.get(place, (order, found)), (order, found), key=lambda choice: choice[0])
    return {place: found for place, (_, found) in best.items()}


def read_cldr(cache, language):
    """The names by time zone, without those that are the same as in English."""
    path = download(f"{CLDR}{language}/timeZoneNames.json", cache / f"cldr-{language}.json")
    found = {}

    def walk(node, keys):
        for key, value in node.items():
            if isinstance(value, dict):
                if "exemplarCity" in value:
                    found["/".join([*keys, key])] = value["exemplarCity"]
                walk(value, [*keys, key])

    walk(json.loads(path.read_text())["main"][language]["dates"]["timeZoneNames"]["zone"], [])
    return found


def clean(name, language):
    """None when the name is not in the script of the language."""
    name = re.sub(r"\s*[(（].*", "", name.replace("\u00ad", ""))
    name = re.split(r"[,،，、;]", name)[0].strip()
    # "city of", "district of".
    name = re.sub(r"^(ciudad de|città di|cidade de|distretto di|distrito de|مدينة) ", "", name)
    if language == "zh":
        name = to_simplified(name)
    if language in ("zh", "ja"):
        # "City" or "metropolitan city", which the names of cities do without.
        name = re.sub(r"(?<=..)(広域|广域|特別|特别)?市$", "", name)
    return name if name and re.search(SCRIPTS.get(language, "."), name) else None


def main():
    cache = pathlib.Path(sys.argv[1])
    cache.mkdir(parents=True, exist_ok=True)
    lines = CITIES.read_text().splitlines()
    comments = [line for line in lines if line.startswith("#")]
    header, *table = [line.split(";") for line in lines if line and not line.startswith("#")]
    cities = [dict(zip(header, row)) for row in table]
    for city in cities:
        city["id"] = f"{city['en']} {city['country']}"

    fixes = {}
    for line in FIXES.read_text().splitlines():
        if line and not line.startswith("#"):
            city, language, name = line.split(";")
            fixes[city, language] = name
    unknown = {city for city, _ in fixes} - {city["id"] for city in cities}
    if unknown:
        sys.exit(f"Unknown cities in {FIXES.name}: {unknown}")

    ids, english_names, geonames, known = read_geonames(cache, cities)
    wikidata = read_wikidata(cache, ids, known, english_names)
    english = read_cldr(cache, "en")
    origins = collections.defaultdict(collections.Counter)
    report = []
    for language, source in LANGUAGES.items():
        cldr = read_cldr(cache, source.cldr)
        for city in cities:
            place = ids.get(city["id"])
            zone = city["zone"]
            # The zone of Rome is also the one of Milan: the city must be the one the zone is named after.
            names_zone = plain(english.get(zone, zone.split("/")[-1])) == plain(city["en"])
            choices = [
                ("fix", fixes.get((city["id"], language))),
                ("CLDR", names_zone and cldr.get(zone, city["en"])),
                *(("Wikidata", wikidata.get(place, {}).get(name)) for name in source.wikidata),
                *(("GeoNames", geonames[place].get(name)) for name in source.geonames),
            ]
            cleaned = [(origin, clean(name, language)) for origin, name in choices if name]
            origin, name = next(((origin, name) for origin, name in cleaned if name), ("English", city["en"]))
            origins[language][origin] += 1
            city[language] = "" if name == city["en"] else name
            report.append([city["id"], language, origin, name, *(f"{o}={n}" for o, n in cleaned)])

    columns = ["en", "country", "region", "zone", "fr", *LANGUAGES]
    table = [";".join(city[column] for column in columns) for city in cities]
    CITIES.write_text("\n".join([*comments, ";".join(columns), *table]) + "\n")
    # To read before accepting the result.
    (cache / "report.tsv").write_text("\n".join("\t".join(row) for row in report) + "\n")
    print("Not in GeoNames:", ", ".join(city["id"] for city in cities if city["id"] not in ids) or "none")
    for language, counts in origins.items():
        print(language, dict(counts.most_common()))


if __name__ == "__main__":
    main()
