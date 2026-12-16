#!/usr/bin/env python3
"""Lint the docs: line-number citations, broken links, [[wikilinks]] (GitHub
doesn't render them) and cited source files that no longer exist. Exits
non-zero on any hit."""

import re
import subprocess
import sys
from pathlib import Path

VAULT = Path(__file__).resolve().parent
REPO = VAULT.parent

# The source extension keeps prose like "10:00" and mermaid `A:::cls` out.
LINE_REF = re.compile(r"`[^`]*\.(?:py|ts|tsx|js|jsx|sh|sql|yml|yaml):\d+(?:-\d+)?[^`]*`")
WIKILINK = re.compile(r"\[\[(.+?)\]\]")
LINK = re.compile(r"\]\(([^)\s]+)\)")
CODE_SPAN = re.compile(r"`[^`]*`")

INLINE_CODE = re.compile(r"`([^`\n]+)`")
SOURCE_EXT = (".py", ".ts", ".tsx", ".js", ".jsx", ".sh", ".sql", ".yml", ".yaml", ".tf")


def docs() -> list[Path]:
    return sorted(p for p in VAULT.rglob("*.md") if ".obsidian" not in p.parts)


def check_line_refs(files: list[Path]) -> list[str]:
    hits = []
    for path in files:
        rel = path.relative_to(VAULT)
        for n, line in enumerate(path.read_text().splitlines(), 1):
            for m in LINE_REF.finditer(line):
                hits.append(f"{rel}:{n}: line-number citation {m.group(0)}")
    return hits


def check_links(files: list[Path]) -> list[str]:
    hits = []
    for path in files:
        rel = path.relative_to(VAULT)
        fenced = False
        for n, line in enumerate(path.read_text().splitlines(), 1):
            if line.lstrip().startswith("```"):
                fenced = not fenced
            if fenced:
                continue
            prose = CODE_SPAN.sub("", line)
            for m in WIKILINK.finditer(prose):
                hits.append(f"{rel}:{n}: wikilink [[{m.group(1)}]], use a Markdown link")
            for m in LINK.finditer(prose):
                target = m.group(1).split("#")[0]
                if not target or "://" in target or target.startswith("mailto:"):
                    continue
                if not (path.parent / target).exists():
                    hits.append(f"{rel}:{n}: broken link ({m.group(1)})")
    return hits


def tracked_files() -> set[str]:
    out = subprocess.run(["git", "ls-files"], cwd=REPO, capture_output=True, text=True, check=False)
    return set(out.stdout.split())


def check_source_paths(files: list[Path]) -> list[str]:
    """A cited path resolves if a tracked file ends with it, so partial paths work."""
    tracked = tracked_files()
    if not tracked:
        return []  # not a git checkout, so skip rather than fail
    hits = []
    for path in files:
        rel = path.relative_to(VAULT)
        for n, line in enumerate(path.read_text().splitlines(), 1):
            for token in INLINE_CODE.findall(line):
                ref = token.strip()
                if not ref.endswith(SOURCE_EXT):
                    continue
                # Globs, placeholders and elided paths aren't real references.
                if any(c in ref for c in " *{}<>[]") or "..." in ref:
                    continue
                ref = ref.removeprefix("./")  # not lstrip: it eats .github's dot
                # A bare extension like ".tf" is prose, not a path.
                if ref.startswith(".") and "/" not in ref:
                    continue
                if any(f == ref or f.endswith("/" + ref) for f in tracked):
                    continue
                hits.append(f"{rel}:{n}: no such source file `{ref}`")
    return hits


def main() -> int:
    files = docs()
    problems = check_line_refs(files) + check_links(files) + check_source_paths(files)
    if not problems:
        print(f"docs: {len(files)} notes clean")
        return 0
    print("\n".join(problems))
    print(f"\n{len(problems)} problem(s). See docs/README.md for the conventions.")
    return 1


if __name__ == "__main__":
    sys.exit(main())
