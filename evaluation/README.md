# Frozen-rule synthetic evaluation

This dataset contains 120 fictional cases: 60 development and 60 held-out, with 30 suspicious, 20 benign and 10 unsupported in each split. Cases use reserved domains/IP examples and must never be visited or executed. `cases.tsv` is the human-readable authoring record; `cases.jsonl` is the frozen runtime input. `freeze.json` pins its SHA-256 and the exact rule/parser source bytes. Predictions are produced by the actual JVM `ReviewService`, without network access.

Labels and category annotations were authored by one development agent. **Zero independent human annotators have reviewed them.** The two-person annotation requirement is unsatisfied; no fabricated names or agreement scores are included. The set deliberately stresses paraphrases, misleading authority, negated/quoted advice, Unicode obfuscation and unsupported scripts. It is not a representative sample of real scams or users. Category labels indicate intended risk cues, while BENIGN/SUSPICIOUS describe the synthetic scenario; structural warnings alone cannot prove fraud.

Reproduce from this branch with the documented JDK/SDK/Gradle setup:

```sh
./gradlew :core:test :core:emitEvaluationPredictions
python3 scripts/evaluate_rules.py
```

The script checks frozen hashes, IDs, exact normalized duplicates and template-family separation; it also publishes cross-split text-similarity flags for review. No shared parameterized template generates both splits. Family declarations and similarity heuristics are not substitutes for independent leakage review. Results include binary category confusion counts, precision/recall with Wilson intervals, coverage, abstentions and every discrepancy. Unsupported examples are not counted as benign true negatives. Suspicious abstentions count against recall.

`results.json` and `results.md` are generated reports, including failed targets. `python3 scripts/evaluate_rules.py --release-gate` deliberately exits nonzero while release acceptance is unmet. A passing build means the harness ran; it does not mean the detection targets passed.

The current provisional holdout misses both planned targets. Allowed product claims remain limited to **experimental local pattern/URL inspection with explicit coverage limits**, never a scam probability, sender authentication or safe verdict. Real financial exposure must route to urgent guidance even when analysis misses a cue. Quoted-context false positives and paraphrase misses are known release limitations.

Do not tune these frozen rules on this holdout and reuse the result as independent validation. For a revised detector, retire disclosed failures into development, version the rules/dataset, and obtain a fresh independently annotated holdout before evaluating release targets. Preserve the v1 results and commits for reproducibility.
