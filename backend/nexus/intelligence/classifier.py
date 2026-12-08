"""Pure inference shared with the Kotlin implementation through portable JSON assets."""

import math
import re
from dataclasses import dataclass


@dataclass(frozen=True)
class Decision:
    category: str
    score: int

    @property
    def lane(self) -> str:
        return (
            "priority"
            if self.score >= 80
            else "grouped"
            if self.score >= 50
            else "quiet"
        )


def _phrases(words: list[str]) -> list[re.Pattern]:
    """Whole words only, matching the Kotlin implementation."""
    return [
        re.compile(
            ("(?<![a-z0-9])" if w[0].isalnum() else "")
            + re.escape(w)
            + ("(?![a-z0-9])" if w[-1].isalnum() else ""),
            re.IGNORECASE,
        )
        for w in words
    ]


class Classifier:
    def __init__(self, rules: list[dict], model: dict, signals: dict | None = None):
        if model["version"] != 1:
            raise ValueError("Unsupported classifier model")
        self.rules = rules
        self.model = model
        signals = signals or {}
        self.keep = _phrases(signals.get("keep", []))
        self.urgent = _phrases(signals.get("urgent", []))
        self.promotion = _phrases(signals.get("promotion", []))

    def decide(self, text: str, critical: bool = False) -> Decision:
        base = self.match(text, critical)
        if critical:
            return base
        def found(patterns):
            return any(p.search(text) for p in patterns)

        if not found(self.keep) and found(self.promotion):
            return Decision(base.category, min(base.score, 40))
        if found(self.urgent):
            return Decision(base.category, max(base.score, 90))
        return base

    def match(self, text: str, critical: bool = False) -> Decision:
        lowered = text.lower()
        for rule in self.rules:
            if any(term in lowered for term in rule["terms"]):
                return Decision(rule["category"], 100 if critical else rule["score"])
        category = self.predict(lowered)
        # Statistical suggestions enter grouped review. Only explicit rules promote urgency.
        return Decision(
            category, 100 if critical else 55 if category != "other" else 30
        )

    def predict(self, text: str) -> str:
        terms = set(re.findall(r"[a-z]+", text.lower())) & self.model["weights"].keys()
        if len(terms) < self.model["minimumTerms"]:
            return "other"
        scores = self.model["priors"].copy()
        for term in sorted(terms):
            for category, weight in self.model["weights"][term].items():
                scores[category] += weight
        best = max(scores, key=scores.get)
        probability = 1 / sum(
            math.exp(value - scores[best]) for value in scores.values()
        )
        return best if probability >= self.model["confidence"] else "other"
