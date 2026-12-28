# Evaluation

Run these commands from the root with the demo stack running.

```bash
python3 scripts/validate-evaluation.py
./scripts/evaluate.sh --mode demo --max-cases 40
```

The current suite contains 40 synthetic cases across catalog and notifications, including missing evidence, conflicting frames and untrusted instructions. Ground truth stays outside agent inputs. Inspect the generated results in evaluation/run-output for each outcome and violation. The disposition metric compares completion versus escalation. It cannot measure whether an explanation is correct.

The scripted replay exercises deterministic decision logic on captured inputs. The Compose smoke test separately exercises HTTP intake, source isolation, MCP and report persistence. The native Mac check exercises real embeddings and model tool calls over fixture data. Validate provider credentials and deployment mapping separately with a known alert, expected timestamp, source file and line. Record failures as well as successful investigations. No production accuracy estimate follows from these examples.
