import pytest

from app.search import first_match, fold, matches


@pytest.mark.parametrize(
    ("text", "folded"),
    [
        ("ἐστί", "εστι"),
        ("Ἡμέρᾳ", "ημερα"),
        ("προϊών", "προιων"),
        ("ΛΟΓΟΣ", "λογοσ"),
        ("λόγος", "λογοσ"),
        ("κατ᾽", "κατ"),
        ("να´", "να"),
        ("Café", "cafe"),
    ],
)
def test_fold_drops_case_accents_and_breathings(text, folded):
    assert fold(text) == folded


@pytest.mark.parametrize(
    ("query", "found"),
    [
        ("", True),
        ("εστι", True),
        ("ΕΣΤΙ is", True),
        ("εστι nature", False),
        ("is ἐστί", True),
    ],
)
def test_every_term_must_be_in_one_of_the_fields(query, found):
    assert matches(["ἐστί", None, "is"], query) is found


def test_a_term_does_not_match_across_two_fields():
    assert not matches(["ab", "cd"], "bc")


def test_first_match_is_the_first_row_with_any_term():
    rows: list[list[str | None]] = [["καὶ", None], ["ἐστί", "is"], ["φύσις", "nature"]]

    assert first_match(rows, "NATURE εστι") == 1
    assert first_match(rows, "λογος") is None
    assert first_match(rows, "") is None
