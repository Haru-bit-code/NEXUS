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


class Classifier:
    def __init__(self, rules: list[dict], model: dict):
        if model["version"] != 1:
            raise ValueError("Unsupported classifier model")
        self.rules = rules
        self.model = model

    def decide(self, text: str, critical: bool = False) -> Decision:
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
