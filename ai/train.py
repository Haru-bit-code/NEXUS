"""Train a reproducible, compact multinomial Naive Bayes vocabulary on synthetic text."""

import argparse
import json
import math
import re
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
OUTPUT = ROOT / "packages/contracts/assets/classifier-v1.json"


def train(corpus):
    counts = {
        label: Counter(
            token for line in lines for token in set(re.findall("[a-z]+", line.lower()))
        )
        for label, lines in sorted(corpus.items())
    }
    vocabulary = sorted(set().union(*counts.values()))
    documents = sum(map(len, corpus.values()))
    return {
        "version": 1,
        "minimumTerms": 2,
        "confidence": 0.85,
        "priors": {k: round(math.log(len(corpus[k]) / documents), 8) for k in counts},
        "weights": {
            term: {
                k: round(math.log((row[term] + 1) / (row.total() + len(vocabulary))), 8)
                for k, row in counts.items()
            }
            for term in vocabulary
        },
    }


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--check",
        action="store_true",
        help="check the committed mobile artifact for drift",
    )
    args = parser.parse_args()
    corpus = json.loads((ROOT / "ai/training/synthetic.json").read_text())
    output = json.dumps(train(corpus), indent=2) + "\n"
    if args.check:
        if OUTPUT.read_text() != output:
            raise SystemExit("Classifier artifact differs. Run python ai/train.py")
    else:
        OUTPUT.write_text(output)
