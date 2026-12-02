"""Convert the Beyond 6m translation CSV to Android resources."""
import argparse
import csv
import json
import re
from pathlib import Path
from xml.sax.saxutils import escape

ROOT = Path(__file__).resolve().parents[1]
LOCALES = {"en": "values", "zh-Hans": "values-b+zh+Hans", "fr": "values-fr",
           "es": "values-es", "ru": "values-ru", "ar": "values-ar"}
FIELD = re.compile(r"\{([A-Za-z0-9_]+)\}")


def name_for(key):
    return re.sub(r"(?<=[a-z0-9])(?=[A-Z])", "_", key.replace(".", "_")).lower()


def android_text(value, fields):
    value = value.replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"')
    value = value.replace("\n", "\\n")
    if fields:
        value = value.replace("%", "%%")
        value = FIELD.sub(lambda match: f"%{fields.index(match.group(1)) + 1}$s", value)
    if value.startswith(("@", "?")):
        value = "\\" + value
    return escape(value)


def generate(source):
    with source.open(encoding="utf-8-sig", newline="") as stream:
        rows = sorted(csv.DictReader(stream), key=lambda row: row["key"])
    app_name = next(row for row in rows if row["key"] == "app.name")
    mapped = {row["key"]: name_for(row["key"]) for row in rows}
    if len(set(mapped.values())) != len(rows):
        raise ValueError("Duplicate Android resource name")
    res = ROOT / "app/src/main/res"
    for locale, folder in LOCALES.items():
        output = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>"]
        for row in rows:
            key = row["key"]
            english = row["en"].replace("{appName}", app_name["en"])
            translation = (row[locale] or row["en"]).replace("{appName}", app_name[locale])
            fields = list(dict.fromkeys(FIELD.findall(english)))
            value = android_text(translation, fields)
            output.append(f'    <string name="{mapped[key]}">{value}</string>')
        output.append("</resources>")
        path = res / folder / "strings.xml"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text("\n".join(output) + "\n", encoding="utf-8", newline="\n")
    (ROOT / "tools/keys.json").write_text(
        json.dumps(mapped, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n",
    )


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("csv", type=Path, nargs="?", default=ROOT / "assets/i18n/strings.csv")
    generate(parser.parse_args().csv)
