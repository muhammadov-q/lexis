import unicodedata
from collections.abc import Iterable

MAX_QUERY_LENGTH = 200


def fold(text: str) -> str:
    return "".join(
        char for char in unicodedata.normalize("NFD", text) if not _is_diacritic(char)
    ).casefold()


def matches(fields: Iterable[str | None], query: str) -> bool:
    text = _folded(fields)
    return all(term in text for term in fold(query).split())


def first_match(rows: Iterable[Iterable[str | None]], query: str) -> int | None:
    terms = fold(query).split()
    for index, fields in enumerate(rows):
        text = _folded(fields)
        if any(term in text for term in terms):
            return index
    return None


def _folded(fields: Iterable[str | None]) -> str:
    return fold("\n".join(field or "" for field in fields))


def _is_diacritic(char: str) -> bool:
    category = unicodedata.category(char)
    return category.startswith("M") or category == "Sk"
