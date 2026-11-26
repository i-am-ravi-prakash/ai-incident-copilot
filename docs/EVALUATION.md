# Evaluation

The 40 frozen cases use `payment-replay-v1`. Each sample contains a wording variant and a distinct replay telemetry bundle. The labels are in `evaluation/ground-truth` and are only read by test/scoring code. Fixture data is marked `REPLAY_EVIDENCE`. Deterministic and real chat modes share the case bundle and tool names.

Run `python3 scripts/validate-evaluation.py` to validate the checked-in set. `FrozenReplayPolicyTest` evaluates all 40 fixture bundles using scripted action policy and checks scoped citation IDs. This test has passed. It makes no provider calls and does no pgvector retrieval.

With a started and seeded application, run `./scripts/evaluate.sh --mode demo --max-cases 5`. The live equivalent takes `--models evaluation/model-configs.local.json`, `--max-cases` and `--max-total-tokens`; add `--fixed` to use fixed evidence collection. The script writes JSON, Markdown and a human claim/citation review CSV. Recall@6 counts distinct annotated source keys retrieved within the first six hits. Disposition/action agreement is a proxy for diagnosis; a reviewer must assess factual support. Failed cases and unknown usage/cost remain explicit. A run with unknown provider usage stops admitting further live work.

Full live comparison, semantic quality, entailment, and HNSW timing results are currently unmeasured.

The Compose replay smoke on 2026-11-26 recorded five model-case outcomes and no failures or action-policy violations. All five matched the scripted disposition/action proxy. Semantic-only and hybrid each returned two annotated source keys across the five one-label queries. This 2/5 fixture result uses deterministic vectors, and the weak retrieval outcome should not be reported as live model quality. The runner recorded a median of 18 ms for these five local outcomes. No provider token usage or cost was available.
