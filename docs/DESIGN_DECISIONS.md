# Design decisions and how to scale them

| Decision | Why | Limit | How to scale |
|---|---|---|---|
| Paper stored as one JSON document | Editing and versioning are simple; a version is a full snapshot | Cannot query inside papers with SQL | Move questions to their own table, or use PostgreSQL JSONB indexes |
| Access token in memory + refresh token in an HttpOnly cookie | Scripts cannot read the refresh token; short-lived access token | Needs a refresh round trip after a page reload | Keep as is; add a device list and per-device sign-out |
| Refresh tokens rotate, stored hashed | A stolen token is detected on reuse | A second tab refreshing at the same moment can sign out | 10-second grace window already added; use a token family id for stricter tracking |
| Generation runs as background jobs, polled by the browser | Proxies cut long requests; progress can be shown | Jobs live in server memory and are lost on restart | Put jobs in Redis/RabbitMQ with a worker; use Server-Sent Events for progress |
| Questions written section by section, unit by unit, 12 at a time | Short answers are not cut off; exact unit weightage | More API calls | Run units in parallel within the provider's rate limit |
| Passage retrieval (BM25 over about 1,500-character chunks) | Uses a whole textbook, or several, inside a fixed prompt size | Keyword based: misses paraphrases | Add embeddings and a vector index (pgvector); rerank the top results |
| Rate limiter in memory | No extra service | Per server; resets on restart | Redis token bucket (for example Bucket4j with Redis) |
| Hibernate `ddl-auto=update` | Zero setup | Cannot rename or drop safely | Flyway migrations, `ddl-auto=validate` |
| Marks computed on the server for every edit | One source of truth for the maths | One request per edit (debounced) | Mirror the formula in the browser and keep the server check at approval |
