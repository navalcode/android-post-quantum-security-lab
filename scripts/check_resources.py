#!/usr/bin/env python3
"""Check that the English and Spanish app resources expose the same arguments."""

import re
import xml.etree.ElementTree as ET
from pathlib import Path

root = Path(__file__).resolve().parents[1] / "app/src/main/res"
pattern = re.compile(r"%[1-9][0-9]*\$[ds]")


def read(path):
    resources = ET.parse(path).getroot().findall("string")
    strings = {item.attrib["name"]: item.text or "" for item in resources}
    assert len(strings) == len(resources), f"Duplicate resources in {path}"
    return strings


english = read(root / "values/strings.xml")
spanish = read(root / "values-es/strings.xml")
assert english.keys() == spanish.keys()
for name, text in english.items():
    assert sorted(pattern.findall(text)) == sorted(pattern.findall(spanish[name])), name
    assert text and spanish[name], name
print(f"{len(english)} bilingual resources with matching arguments")
