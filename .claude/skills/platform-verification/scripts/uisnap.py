#!/usr/bin/env python3
# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""Prints a uiautomator dump as a short outline: one line per node with text or an action, with its centre in pixels.
Usage: adb -s <serial> exec-out uiautomator dump /dev/tty | python3 -I .claude/skills/platform-verification/scripts/uisnap.py"""
import re
import sys
import xml.etree.ElementTree as ET

raw = sys.stdin.read()
raw = raw[raw.index("<?xml"):raw.rindex("</hierarchy>") + len("</hierarchy>")]
root = ET.fromstring(raw)


def centre(bounds):
    x1, y1, x2, y2 = map(int, re.findall(r"-?\d+", bounds))
    return (x2 - x1) * (y2 - y1), (x1 + x2) // 2, (y1 + y2) // 2


def describe(node):
    a = node.attrib
    area, cx, cy = centre(a.get("bounds", "[0,0][0,0]"))
    if area <= 0:
        return None
    label = a.get("text") or a.get("content-desc") or a.get("hint") or ""
    flags = [name for name, key in (("tap", "clickable"), ("hold", "long-clickable"), ("scroll", "scrollable")) if a.get(key) == "true"]
    if a.get("checkable") == "true":
        flags.append("on" if a.get("checked") == "true" else "off")
    flags += [name for name in ("selected", "focused", "password") if a.get(name) == "true"]
    if a.get("enabled") == "false":
        flags.append("disabled")
    if not label and not flags:
        return None
    kind = a.get("class", "").rsplit(".", 1)[-1]
    rid = a.get("resource-id", "").rsplit("/", 1)[-1]
    text = f'"{label}"' if label else ""
    return " ".join(p for p in (kind, text, f"#{rid}" if rid else "", " ".join(flags), f"@{cx},{cy}") if p)


def walk(node, depth):
    line = describe(node)
    if line:
        print("  " * depth + line)
        depth += 1
    for child in node:
        walk(child, depth)


packages = {n.attrib.get("package") for n in root.iter("node")}
print("rotation", root.attrib.get("rotation"), "·", ", ".join(sorted(p for p in packages if p)))
walk(root, 0)
