# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Fails on a primary constructor `val` or `var` that only the class's initialization reads, the IDE's "Constructor
parameter is never used as a property": a plain parameter says the same without keeping a field alive for the object's
whole life. The compiler does not report it, so nothing else stops one from coming back.

It reads the way the IDE's inspection does. A use in a property's initializer, an `init` block, or the supertype call
needs no property; one in a function, a getter, a lambda, an object, a nested class, another parameter's default, or a
`by` delegation does, and so does any `.name` or `::name`. A class that cannot take a plain parameter (data, value,
annotation, expect or actual) or a parameter with an annotation or `override` is left alone. A property that is not
private also counts as read when another Kotlin file of the repository names it at all, which keeps every uncertain
case on the quiet side: a missed one costs nothing, a false one blocks a commit.

With paths it checks those files, with `--staged` the staged Kotlin files as staged (.githooks/pre-commit), with `--hook`
the file a Claude Code edit wrote (from the hook's JSON on stdin, .claude/settings.json), and with nothing every tracked
Kotlin file (tests.yml); exits 1 on any finding (2 for the hook).
"""

import json
import os
import re
import subprocess
import sys

CLASS = re.compile(r"\bclass\s+([A-Za-z_]\w*)")
SKIPPED_CLASS_MODIFIERS = {"data", "value", "annotation", "expect", "actual"}
MODIFIERS = {
    "private", "protected", "internal", "public", "override", "open", "final", "abstract", "lateinit", "const",
    "inline", "sealed", "inner", "enum", "companion", "data", "value", "annotation", "expect", "actual", "external",
    "suspend", "operator", "infix", "tailrec", "fun", "crossinline", "noinline", "vararg",
}
CONTROL_KEYWORDS = {"if", "for", "while", "when", "catch"}
BLOCK_KEYWORDS = {"else", "try", "finally", "do", "when"}
IDENTIFIER = re.compile(r"[A-Za-z_]\w*")
WORD = re.compile(r"\w+")
# A member named after a `.` or `::`, the line break a call chain may put between them included.
ACCESS = re.compile(r"(?:\.|::)\s*([A-Za-z_]\w*)")


def code_only(text):
    """The text with comments and string literals blanked to spaces, keeping a string template's `$name` and `${…}`, so
    that every offset still points at the same character."""
    out = list(text)
    i, n = 0, len(text)

    def blank(start, end):
        for k in range(start, end):
            if out[k] != "\n":
                out[k] = " "

    def string(start, raw):
        """Blanks a string from its opening quote, recursing into templates; returns the offset after it."""
        quote = '"""' if raw else '"'
        j = start + len(quote)
        blank(start, j)
        while j < n:
            if not raw and text[j] == "\\":
                blank(j, min(j + 2, n))
                j += 2
            elif text.startswith(quote, j):
                end = j + len(quote)
                while raw and end < n and text[end] == '"':
                    end += 1
                blank(j, end)
                return end
            elif text.startswith("${", j):
                j = template(j + 2)
            elif text[j] == "$" and j + 1 < n and (text[j + 1].isalpha() or text[j + 1] == "_"):
                j = IDENTIFIER.match(text, j + 1).end()
            else:
                blank(j, j + 1)
                j += 1
        return j

    def template(j):
        depth = 1
        while j < n and depth:
            j = skip(j)
            if j >= n:
                break
            if text[j] == "{":
                depth += 1
            elif text[j] == "}":
                depth -= 1
            j += 1
        return j

    def skip(j):
        """Steps over a comment or a string starting at j, returning the next offset to look at."""
        while j < n:
            if text.startswith("//", j):
                end = text.find("\n", j)
                end = n if end < 0 else end
                blank(j, end)
                j = end
            elif text.startswith("/*", j):
                end = text.find("*/", j + 2)
                end = n if end < 0 else end + 2
                blank(j, end)
                j = end
            elif text.startswith('"""', j):
                j = string(j, raw=True)
            elif text[j] == '"':
                j = string(j, raw=False)
            elif text[j] == "`":
                # A backticked name (a test's sentence) may hold an apostrophe or a quote, which opens nothing.
                end = text.find("`", j + 1)
                j = n if end < 0 else end + 1
            elif text[j] == "'":
                end = j + 1
                while end < n and text[end] != "'":
                    end += 2 if text[end] == "\\" else 1
                blank(j, min(end + 1, n))
                j = end + 1
            else:
                return j
        return j

    while i < n:
        i = skip(i)
        i += 1
    return "".join(out)


def closing(code, start):
    """The offset of the bracket closing the one at start, or len(code)."""
    pairs = {"(": ")", "[": "]", "{": "}", "<": ">"}
    opening = code[start]
    depth = 0
    for k in range(start, len(code)):
        if code[k] == opening:
            depth += 1
        elif code[k] == pairs[opening]:
            depth -= 1
            if depth == 0:
                return k
    return len(code)


def word_before(code, end):
    """The identifier ending right before end, whitespace skipped, and its start."""
    k = end
    while k > 0 and code[k - 1].isspace():
        k -= 1
    start = k
    while start > 0 and (code[start - 1].isalnum() or code[start - 1] == "_"):
        start -= 1
    return code[start:k], start


def last_char_before(code, end):
    k = end
    while k > 0 and code[k - 1].isspace():
        k -= 1
    return (code[k - 1], k - 1) if k > 0 else ("", -1)


def opens_function(code, brace):
    """Whether the `{` at brace opens a lambda, an object, or a function rather than a control flow block."""
    char, at = last_char_before(code, brace)
    if char == ")":
        depth = 0
        k = at
        while k >= 0:
            if code[k] == ")":
                depth += 1
            elif code[k] == "(":
                depth -= 1
                if depth == 0:
                    break
            k -= 1
        word, _ = word_before(code, k)
        return word not in CONTROL_KEYWORDS
    if char == ">" and at > 0 and code[at - 1] == "-":
        return False
    word, _ = word_before(code, brace)
    return word not in BLOCK_KEYWORDS


def members(code, start, end):
    """The (start, end) spans of the declarations at the top of the class body between start and end."""
    spans = []
    k = start
    member_start = None
    while k < end:
        char = code[k]
        if char in "({[":
            if member_start is None:
                member_start = k
            k = closing(code, k) + 1
            if char == "{":
                # A block ends a declaration unless the next line continues the expression it is part of.
                rest = code[k:end].lstrip()
                if not rest.startswith((".", "?.", "?:", "&&", "||", "+", "-", "*", "/", "=", "(", "as ", "by ",
                                        "else", "catch", "finally", "get", "set")):
                    spans.append((member_start, k))
                    member_start = None
            continue
        if char == ";" or (char == "\n" and member_start is not None and not continues(code, k, end)):
            if member_start is not None:
                spans.append((member_start, k))
                member_start = None
        elif not char.isspace() and member_start is None:
            member_start = k
        k += 1
    if member_start is not None:
        spans.append((member_start, end))
    return spans


def continues(code, newline, end):
    """Whether the declaration goes on after the line break at newline."""
    before, _ = last_char_before(code, newline)
    if before in "=.,(:+-*/&|?<>!" or code[:newline].rstrip().endswith((" by", " get()", " set(value)")):
        return True
    rest = code[newline:end].lstrip()
    return rest.startswith((".", "?.", "?:", "&&", "||", "=", ":", "by ", "get(", "get ", "set(", "set ", "private set",
                            "internal set", "protected set", "+", "-", "*", "/", "as ", "else"))


def declaration_kind(code, span):
    """`property`, `init` or `other` for a member, with the offset its initializer starts at for a property."""
    k = span[0]
    while True:
        while k < span[1] and code[k].isspace():
            k += 1
        if code.startswith("@", k):
            match = IDENTIFIER.match(code, k + 1)
            k = match.end() if match else k + 1
            if k < span[1] and code[k] == ":":
                match = IDENTIFIER.match(code, k + 1)
                k = match.end() if match else k + 1
            while k < span[1] and code[k] in ".":
                match = IDENTIFIER.match(code, k + 1)
                k = match.end() if match else k + 1
            if k < span[1] and code[k] == "(":
                k = closing(code, k) + 1
            continue
        match = IDENTIFIER.match(code, k)
        if not match:
            return "other", None
        word = match.group(0)
        if word == "init":
            return "init", match.end()
        if word in ("val", "var"):
            k = match.end()
            while k < span[1]:
                char = code[k]
                if char in "(<[":
                    k = closing(code, k) + 1
                    continue
                if char == "=" and code[k + 1:k + 2] != "=" and code[k - 1:k] not in "!<>=":
                    return "property", k + 1
                if code.startswith("by", k) and not (code[k - 1].isalnum() or code[k + 2:k + 3].isalnum()):
                    return "property", k + 2
                if code.startswith("get", k) or code.startswith("set", k):
                    return "other", None
                if char == "{":
                    return "other", None
                k += 1
            return "property", span[1]
        if word in MODIFIERS - {"fun"}:
            k = match.end()
            continue
        return "other", None


def accessor_start(code, initializer, end):
    """Where a getter or setter after a property's initializer starts, or end."""
    match = re.compile(r"\n\s*(?:(?:private|internal|protected|public)\s+)?(?:get|set)\b").search(code, initializer, end)
    return match.start() if match else end


def needs_property(code, name, body_start, body_end):
    """Whether any use of name between body_start and body_end reads the property rather than the parameter."""
    pattern = re.compile(r"(?<!\w)" + re.escape(name) + r"(?!\w)")
    spans = members(code, body_start, body_end)
    for match in pattern.finditer(code, body_start, body_end):
        offset = match.start()
        before, _ = last_char_before(code, offset)
        if before == "." or code[max(0, offset - 2):offset] == "::":
            return True
        after = code[match.end():body_end].lstrip()
        if after.startswith("=") and not after.startswith("=="):
            # An assignment writes the property; a named argument is no use at all.
            enclosing = code.rfind("(", body_start, offset)
            if enclosing < 0 or closing(code, enclosing) < offset:
                return True
            continue
        span = next((span for span in spans if span[0] <= offset < span[1]), None)
        if span is None:
            return True
        kind, initializer = declaration_kind(code, span)
        if kind == "other" or offset < initializer:
            return True
        if kind == "property" and offset >= accessor_start(code, initializer, span[1]):
            return True
        if kind == "init":
            opening = code.find("{", initializer)
            if opening < 0 or offset <= opening:
                return True
            scan_from = opening + 1
        else:
            scan_from = initializer
        if inside_function(code, scan_from, offset):
            return True
    return False


def inside_function(code, start, offset):
    """Whether offset sits in a lambda, object, or function opened between start and offset."""
    stack = []
    for k in range(start, offset):
        if code[k] == "{":
            stack.append(opens_function(code, k))
        elif code[k] == "}" and stack:
            stack.pop()
    return any(stack)


def parameters(code, opening, end):
    """The (name, modifiers, annotated) of each property declared in the parameter list between opening and end."""
    result = []
    k = opening + 1
    start = k
    while k <= end:
        if k == end or code[k] == ",":
            text = code[start:k].strip()
            if text:
                head = text.split("=", 1)[0].split(":", 1)[0]
                words = head.split()
                if "val" in words or "var" in words:
                    keyword = "val" if "val" in words else "var"
                    position = words.index(keyword)
                    if position + 1 < len(words):
                        result.append((words[position + 1], set(words[:position]), "@" in head))
            start = k + 1
        elif code[k] in "([{<":
            if code[k] == "<" and not re.match(r"<\s*[\w*?]", code[k:]):
                k += 1
                continue
            k = closing(code, k)
        k += 1
    return result


def candidates(code):
    """(name, offset, private) of every constructor property that only the class's initialization reads."""
    found = []
    for match in CLASS.finditer(code):
        line_start = code.rfind("\n", 0, match.start()) + 1
        modifiers = set(code[line_start:match.start()].split())
        if modifiers & SKIPPED_CLASS_MODIFIERS or "::" in code[max(0, match.start() - 2):match.start()]:
            continue
        k = match.end()
        while k < len(code) and code[k].isspace():
            k += 1
        if code.startswith("<", k):
            k = closing(code, k) + 1
        header = re.compile(r"\s*(?:(?:@[\w.]+(?:\([^)]*\))?|private|internal|protected|public)\s+)*constructor\s*")
        header_match = header.match(code, k)
        if header_match:
            k = header_match.end()
        while k < len(code) and code[k].isspace():
            k += 1
        if not code.startswith("(", k):
            continue
        parameters_end = closing(code, k)
        declared = parameters(code, k, parameters_end)
        if not declared:
            continue
        brace = None
        j = parameters_end + 1
        while j < len(code):
            char = code[j]
            if char == "{":
                brace = j
                break
            if char in "([<":
                j = closing(code, j) + 1
                continue
            if char == "\n" and not continues(code, j, len(code)) and code[j:].lstrip()[:1] not in (":", "{", "where"):
                break
            j += 1
        supertypes = code[parameters_end + 1:brace if brace is not None else j]
        for name, parameter_modifiers, annotated in declared:
            if annotated or parameter_modifiers & {"override", "vararg", "open", "abstract"}:
                continue
            # In the supertype list a call reads the parameter, a `by` delegation the property.
            if re.search(r"\bby\s+" + re.escape(name) + r"(?!\w)", supertypes) or default_reads(code, name, k, parameters_end):
                continue
            if brace is not None and needs_property(code, name, brace + 1, closing(code, brace)):
                continue
            found.append((name, k, "private" in parameter_modifiers))
    return found


def default_reads(code, name, opening, end):
    """Whether another parameter's default value reads name."""
    return bool(re.search(r"=[^,]*(?<![\w.])" + re.escape(name) + r"(?!\w)", code[opening:end]))


class NamedElsewhere:
    """Whether a tracked Kotlin file other than the judged one names an identifier at all: a property that is not private
    may be read there through an implicit receiver (`with`, a `when` smart cast, an extension), which only the compiler
    could tell apart. The files are read once, on the first question."""

    def __init__(self):
        self.files_by_name = None

    def __call__(self, name, path):
        if self.files_by_name is None:
            self.files_by_name = {}
            for other in tracked_kotlin():
                text = read_file(other)
                for word in set(WORD.findall(text or "")):
                    self.files_by_name.setdefault(word, set()).add(other)
        return bool(self.files_by_name.get(name, set()) - {path})


def findings(path, text, read_elsewhere):
    """`path:line: message` for every finding in text; read_elsewhere(name) says whether another file names it."""
    code = code_only(text)
    accessed = set(ACCESS.findall(code))
    report = []
    for name, offset, private in candidates(code):
        if name in accessed or (not private and read_elsewhere(name)):
            continue
        line = code.count("\n", 0, offset) + 1
        report.append(f"{path}:{line}: `{name}` is read only while the object is built; drop its `val`/`var` "
                      "(and visibility) to make it a plain constructor parameter.")
    return report


def tracked_kotlin():
    return subprocess.run(["git", "ls-files", "--", "*.kt"], check=True, capture_output=True, text=True).stdout.split()


def read_file(path):
    if not os.path.isfile(path):
        return None
    with open(path, encoding="utf-8", errors="replace") as file:
        return file.read()


def staged(path):
    result = subprocess.run(["git", "show", f":{path}"], capture_output=True)
    return result.stdout.decode("utf-8", "replace") if result.returncode == 0 else None


def judged(paths, read=read_file):
    named_elsewhere = NamedElsewhere()
    report = []
    for path in paths:
        text = read(path) if path.endswith(".kt") else None
        if text is not None:
            report += findings(path, text, lambda name: named_elsewhere(name, path))
    return report


def main(arguments):
    if "--hook" in arguments:
        path = ((json.load(sys.stdin).get("tool_input") or {}).get("file_path")) or ""
        if not path.endswith(".kt") or not os.path.isfile(path):
            return 0
        top = subprocess.run(
            ["git", "-C", os.path.dirname(path), "rev-parse", "--show-toplevel"], capture_output=True, text=True,
        ).stdout.strip()
        if not top:
            return 0
        os.chdir(top)
        report = judged([os.path.relpath(os.path.realpath(path), os.path.realpath(top))])
        if report:
            print("\n".join(report), file=sys.stderr)
            return 2
        return 0
    if "--staged" in arguments:
        paths = subprocess.run(
            ["git", "diff", "--cached", "--name-only", "--diff-filter=ACMR", "--", "*.kt"],
            check=True, capture_output=True, text=True,
        ).stdout.split()
        report = judged(paths, staged)
    else:
        report = judged(arguments or tracked_kotlin())
    if report:
        print("\n".join(report))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
