# Evaluation

The 40 frozen cases use `payment-replay-v1`. Each sample contains a wording variant and a distinct replay telemetry bundle. The labels are in `evaluation/ground-truth` and are only read by test/scoring code. Fixture data is marked `REPLAY_EVIDENCE`. Deterministic and real chat modes share the case bundle and tool names.

Run `python3 scripts/validate-evaluation.py` to validate the checked-in set. `FrozenReplayPolicyTest` evaluates all 40 fixture bundles using scripted action policy and checks scoped citation IDs. This test has passed. It makes no provider calls and does no pgvector retrieval.

With a started and seeded application, run `./scripts/evaluate.sh --mode demo --max-cases 5`. The live equivalent takes `--models evaluation/model-configs.local.json`, `--max-cases` and `--max-total-tokens`; add `--fixed` to use fixed evidence collection. The script writes JSON, Markdown and a human claim/citation review CSV. Recall@6 counts distinct annotated source keys retrieved within the first six hits. Disposition/action agreement is a proxy for diagnosis; a reviewer must assess factual support. Failed cases and unknown usage/cost remain explicit. A run with unknown provider usage stops admitting further live work.

Full chat comparison, factual entailment and HNSW timing remain unmeasured.

The Compose replay smoke on 2026-11-26 recorded five model-case outcomes and no failures or action-policy violations. All five matched the scripted disposition/action proxy. Semantic-only and hybrid each returned two annotated source keys across the five one-label queries. This 2/5 fixture result uses deterministic vectors, and the weak retrieval outcome should not be reported as live model quality. The runner recorded a median of 18 ms for these five local outcomes. No provider token usage or cost was available.

## Local retrieval comparison

Run `python3 scripts/score-retrieval.py` on a seeded live stack. This experiment used PostgreSQL exact vector search over the 21 seed documents and Ollama `nomic-embed-text:v1.5` (digest prefix `0a109f422b47`, 768 dimensions). Each of the 40 frozen questions had one annotated source. The runner scored returned chunks against source keys locally. No chat inference contributed to these scores.

| Strategy | Recall@3 | Recall@6 | MRR@6 | Median request time |
| --- | ---: | ---: | ---: | ---: |
| Semantic | 0.300 | 0.450 | 0.198 | 130.1 ms |
| Lexical with fallback | 0.325 | 0.425 | 0.206 | 10.1 ms |
| Strict hybrid | 0.300 | 0.450 | 0.198 | 118.9 ms |
| Hybrid with fallback and source diversity | 0.325 | 0.525 | 0.255 | 134.9 ms |

In an earlier pass, relaxing prose alone retrieved 17/40 relevant sources at six, one fewer than strict hybrid. Prioritizing one chunk per source before allowing second chunks raised that to 21/40. The remaining 19 misses warrant review. Search can return useful sources absent from single-source annotations.

The four strategies ran in a fixed order against the same local service. Cache effects and CPU contention affect request times. These are single-run observations. The development cases informed the retrieval change, so the results cannot estimate performance on unseen questions.

## Chat compatibility versus investigation quality

A local CPU-only run on an 8 GB Apple silicon host used Docker Desktop with about 3.8 GiB available to containers. The Spring AI `OllamaToolProbe` passed for `qwen2.5:1.5b` (digest prefix `65ec06548149`, 4096-token context). It took 95.82 seconds and required one native `ops_get_database_metrics` request with an empty argument object. This isolates the model adapter. The test does not provide any tool observations or prove diagnosis quality.

The initial Docker-only `./scripts/validate-ollama.sh` check did **not** pass. With the default 16384-token context, the Ollama runner failed to load the chat model. With one loaded model and a 4096-token context, the runner loaded but the application reported `INVESTIGATION_FAILED`. No Docker-only live report passed citation checks. The scripted investigator never substitutes for a failed live run. OpenAI was not called.

## Native Mac validation

The earlier Ollama container logged HTTP 500 at exactly 120 seconds on the second application attempt. That matches the Spring AI local read timeout. The timestamp alone cannot distinguish client cancellation from a provider failure. The isolated request took 92 seconds, leaving little headroom for the longer investigation prompt. Docker Desktop had a 3.8 GiB memory limit and another active stack.

With [the Mac launcher](development/SETUP.md#apple-silicon-with-8-gb), Ollama 0.13.5 identified the Apple M1 Metal backend. The chat and embedding digests matched the previous Docker runs. Investigation `1b179e7e-51e5-49c4-907d-ac5b567b78ea` reached ANALYSIS_COMPLETE after two model calls. The first model step took 6632 ms and requested database metrics and knowledge search. Both returned evidence. The final structured report passed the application's citation and live smoke checks.

The result demonstrates the complete health-check path. It does not measure diagnosis accuracy, guarantee that the cited prose is correct, or establish live recovery success. In particular, the model summarized service health from a limited snapshot. Inspect the measurements before relying on a conclusion.
