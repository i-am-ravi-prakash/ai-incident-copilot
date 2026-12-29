# Local walkthrough

Follow the [two-repository setup](development/SETUP.md#quick-start). Run `./scripts/dev-up.sh --mode demo` then `./scripts/demo.sh`. Sign in using the generated viewer account. Select the catalog incident and expand the evidence linked to the observation. Check the source frame, version marker and recommendation. Select the notifications incident and compare its service, environment and timeout. The two investigations should have different source and knowledge evidence.

Sign in as operator to queue a new question for a registered scope. The example logs and source are fixed replay inputs. Changing the question does not generate new logs. Use the [provider guide](API.md) to configure your own data.

Run `python3 scripts/check-console.py` immediately after the demo to check both reports and the support pages. Run `./scripts/dev-down.sh` when finished.
