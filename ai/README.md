# Local intelligence baseline

Run `python3 ai/train.py` from the repository root to reproduce the portable model in `packages/contracts/assets/classifier-v1.json`. Run `python3 ai/train.py --check` to verify the artifact is current. Training uses the Python standard library. The training corpus is synthetic and stored outside Android assets.

The Python and Kotlin inference implementations apply ordered priority rules first. When none matches, they score distinct known tokens with a small Naive Bayes model. They require at least two known terms and posterior probability of 0.85. A confident statistical category enters grouped review with a score of 55. Weak evidence enters quiet at 30. The critical override remains 100. An unavailable mobile model falls back to rules. Android applies sensitive-content exclusions before classification. No remote inference call is needed.

The synthetic briefing groups events by classifier topic, sorts by score and time, and selects an existing title as the headline. Original communication threads remain separate. This implementation provides a deterministic baseline for future embedding-based grouping and abstractive summarization. Fixture tests measure compatibility, not real-world accuracy.
