# Development roadmap

| Stage | Status | Outcome and acceptance evidence |
| --- | --- | --- |
| 1 · Migrate the vertical slice | Implemented | One FastAPI process, durable routing, idempotent analytics and encrypted pairing. The existing Next.js gateway and Kotlin client continue to use the v1 wire format. SQLite is the default. PostgreSQL compatibility is covered by a prior-schema test. |
| 2 · First offline intelligence artifact | Implemented baseline | Python trains a compact text classifier from bundled synthetic examples. Kotlin loads the exported weights, abstains on weak evidence and leaves priority rules in control. The Python briefing groups mock signals by topic and extracts a representative original title. |
| 3 · Evaluate intelligence on representative inputs | Next | Establish opt-in, de-identified evaluation data, measure per-category precision, multilingual coverage, abstention, APK size and latency. Compare richer semantic models with the rules-plus-classifier baseline. Gate model updates on Python/Kotlin parity, OTP exclusion and critical-alert handling. |
| 4 · Device quality and identity | Planned | Exercise OEM and Android-version differences, periodic scheduling, permission revocation, real Gmail test-account consent and multi-day offline recovery. Add a Room migration only with populated upgrade fixtures and rollback testing. |
| 5 · Production sync design | Planned | Versioned database migrations, tenant isolation, rate limits, audited device enrollment, stronger replay protection, key recovery decisions and operational monitoring. Continue sharing encrypted category counts by default. |
| 6 · Selective NestJS extraction | Conditional | Extract a bounded module when measured deployment or scaling needs justify it. First candidate is the analytics receipt consumer. Gate cutover on OpenAPI compatibility, historical replay and matching totals; retain Python for intelligence. |

The baseline uses supervised keyword evidence and topic labels. General-purpose embeddings, generative summaries, full SMS/MMS duties and production deployment are future work. Each stage can ship without changing the approved navigation or granting broader phone permissions.
