# ADR 001 · Two deployable NestJS services

Historical decision from 4 December 2026. Superseded by [ADR 004](004-fastapi-monolith.md) on 5 December 2026.

The phone must route notifications without connectivity. The laptop needs a reproducible inbox and independent analytics. Splitting every screen into a service would add remote dependencies before the data owners and workloads justify them.

Android owns device routing, preferences, SMS notification threads and review history in private SQLite. Next.js owns the browser session, OAuth callbacks and same-origin gateway. The router owns the synthetic inbox, its outbox and dispatcher history. A pairing module shares the router process and owns the opaque relay table. The analytics service owns its receipts and derives counts from them. Both NestJS applications wire ports to HTTP and PostgreSQL adapters at startup. Domain and application code can run without Nest or a database.

One local PostgreSQL instance hosts three named schemas. Services issue queries only against their own schemas. Compose uses a shared development database principal. Production isolation would require distinct database grants. Startup DDL supports a fresh local installation. Introduce versioned migrations before changing a deployed schema.

Each inserted sample creates one outbox row in the same SQL statement. A publisher retries outstanding events every three seconds. Analytics accepts a versioned event and deduplicates on its primary key. An acknowledgement lost after commit causes a harmless replay. Counts may lag the inbox while analytics is unavailable. A bounded journal records publication successes and retries.

A broker and independent identity, mail and SMS servers would increase operational cost for this workload. SQLite alone would simplify the laptop but would leave service ownership and durable delivery untested. Revisit the deployment split when a module needs an independent scaling or access policy.
