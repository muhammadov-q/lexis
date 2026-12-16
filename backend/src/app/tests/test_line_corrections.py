from app.prediction import BoxResponse, GlossResponse, PredictionItem
from app.recognitions.corrections import correct_words
from ml.translator import Gloss

SOUL = GlossResponse(lemma="ψυχή", translation="soul", definition="noun: soul")
AND = Gloss(lemma="καί", translation="and", definition="conjunction: and")


def old(*texts: str, translation: str | None = "the soul") -> list[PredictionItem]:
    return [
        PredictionItem(
            text=text,
            probabilities={text: 0.8},
            box=BoxResponse(x=100 * i, y=0, w=50, h=20),
            line=2,
            gloss=SOUL if text == "ψυχὴ" else None,
            line_translation=translation,
        )
        for i, text in enumerate(texts)
    ]


def boxes(count: int) -> list[tuple[int, int, int, int]]:
    return [(i, 1, 1, 1) for i in range(count)]


def test_a_word_left_as_it_was_keeps_what_the_model_said_but_moves_its_box():
    words, _ = correct_words(
        old("καιἡ", "ψυχὴ"), ["καὶ", "ἡ", "ψυχὴ"], boxes(3), [None] * 3
    )

    soul = words[2]
    assert soul.probabilities == {"ψυχὴ": 0.8}
    assert soul.gloss == SOUL
    assert not soul.corrected
    assert soul.box == BoxResponse(x=2, y=1, w=1, h=1)


def test_a_changed_word_is_the_users_with_no_machine_confidence():
    words, _ = correct_words(
        old("καιἡ", "ψυχὴ"), ["καὶ", "ἡ", "ψυχὴ"], boxes(3), [AND, None, None]
    )

    assert [(w.text, w.corrected, w.probabilities) for w in words[:2]] == [
        ("καὶ", True, {}),
        ("ἡ", True, {}),
    ]
    assert words[0].gloss == GlossResponse(**AND.__dict__)
    assert words[1].gloss is None
    assert {w.line for w in words} == {2}


def test_a_corrected_word_stays_corrected_when_the_line_is_corrected_again():
    first, _ = correct_words(old("ψυχη"), ["ψυχὴ"], boxes(1), [None])
    again, _ = correct_words(first, ["ψυχὴ", "ἐστί"], boxes(2), [None, None])

    assert again[0].corrected


def test_the_line_translation_goes_when_the_text_changes():
    words, _ = correct_words(old("ψυχη"), ["ψυχὴ"], boxes(1), [None])

    assert words[0].line_translation is None


def test_the_line_translation_stays_when_the_text_is_the_same():
    words, _ = correct_words(old("ψυχὴ"), ["ψυχὴ"], boxes(1), [None])

    assert words[0].line_translation == "the soul"


def test_each_old_word_moves_to_the_word_that_took_its_place():
    _, moved = correct_words(
        old("ἡ", "καιἡ", "ψυχὴ", "δέ", "ἐστί"),
        ["ἡ", "καὶ", "ἡ", "ψυχὴ", "ἐστί"],
        boxes(5),
        [None] * 5,
    )

    assert moved == [0, 1, 3, 4, 4]


def test_a_removed_last_word_moves_to_the_last_word_left():
    _, moved = correct_words(old("ψυχὴ", "δέ"), ["ψυχὴ"], boxes(1), [None])

    assert moved == [0, 0]
