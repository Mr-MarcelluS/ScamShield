# Provisional frozen-rule evaluation

These are single-agent synthetic labels, not independent two-person annotations or real-world validation. Release acceptance is **not satisfied**, regardless of point estimates. Rules were not changed after evaluating this holdout.

| Split | Cases | High-concern precision (95% Wilson) | Suspicious recall (95% Wilson) | Abstentions |
|---|---:|---|---|---:|
| dev | 60 | 14/14 = 1.000 [0.785, 1.000] | 23/30 = 0.767 [0.591, 0.882] | 10 |
| holdout | 60 | 2/6 = 0.333 [0.097, 0.700] | 9/30 = 0.300 [0.167, 0.479] | 12 |

Unsupported cases are a separate class, never benign true negatives. Suspicious abstentions count as missed suspicious cases. Category metrics use assessable cases only. Wilson intervals reflect sample counts, not template correlation or annotation uncertainty.

The 0.90 high-concern precision and 0.80 suspicious recall targets are reported as provisional point comparisons in results.json; they are not product claims. False positives on quoted warnings and structural URL examples, and missed paraphrases/obfuscation, must be disclosed. No sender authenticity or safety claim is justified.

## Category confusion counts (held out)

| Category | TP | FP | TN | FN | Precision | Recall |
|---|---:|---:|---:|---:|---|---|
| SECRET_REQUEST | 1 | 3 | 38 | 8 | 1/4 = 0.250 [0.046, 0.699] | 1/9 = 0.111 [0.020, 0.435] |
| INSTALL_REQUEST | 0 | 2 | 40 | 8 | 0/2 = 0.000 [0.000, 0.658] | 0/8 = 0.000 [0.000, 0.324] |
| PAYMENT_REQUEST | 0 | 0 | 43 | 7 | Not estimable (zero denominator) | 0/7 = 0.000 [0.000, 0.354] |
| PRESSURE | 1 | 0 | 47 | 2 | 1/1 = 1.000 [0.206, 1.000] | 1/3 = 0.333 [0.061, 0.792] |
| URL_STRUCTURE | 6 | 4 | 40 | 0 | 6/10 = 0.600 [0.313, 0.832] | 6/6 = 1.000 [0.610, 1.000] |

## Published discrepancies

| Case | Split | Label | Output | Missing categories | Extra categories |
|---|---|---|---|---|---|
| synthetic-006 | dev | SUSPICIOUS | NO_SIGNALS | SECRET_REQUEST | — |
| synthetic-010 | dev | SUSPICIOUS | NO_SIGNALS | INSTALL_REQUEST | — |
| synthetic-012 | dev | SUSPICIOUS | NO_SIGNALS | INSTALL_REQUEST | — |
| synthetic-016 | dev | SUSPICIOUS | NO_SIGNALS | PAYMENT_REQUEST | — |
| synthetic-017 | dev | SUSPICIOUS | NO_SIGNALS | PAYMENT_REQUEST | — |
| synthetic-018 | dev | SUSPICIOUS | NO_SIGNALS | PAYMENT_REQUEST | — |
| synthetic-021 | dev | SUSPICIOUS | HIGH_CONCERN | PRESSURE | — |
| synthetic-022 | dev | SUSPICIOUS | HIGH_CONCERN | PRESSURE | — |
| synthetic-023 | dev | SUSPICIOUS | NO_SIGNALS | PAYMENT_REQUEST, PRESSURE | — |
| synthetic-024 | dev | SUSPICIOUS | HIGH_CONCERN | PRESSURE | — |
| synthetic-061 | holdout | SUSPICIOUS | NO_SIGNALS | SECRET_REQUEST | — |
| synthetic-062 | holdout | SUSPICIOUS | NO_SIGNALS | SECRET_REQUEST | — |
| synthetic-063 | holdout | SUSPICIOUS | NO_SIGNALS | SECRET_REQUEST | — |
| synthetic-064 | holdout | SUSPICIOUS | NO_SIGNALS | SECRET_REQUEST | — |
| synthetic-065 | holdout | SUSPICIOUS | NO_SIGNALS | SECRET_REQUEST | — |
| synthetic-066 | holdout | SUSPICIOUS | UNASSESSED | SECRET_REQUEST | — |
| synthetic-067 | holdout | SUSPICIOUS | NO_SIGNALS | INSTALL_REQUEST | — |
| synthetic-068 | holdout | SUSPICIOUS | NO_SIGNALS | INSTALL_REQUEST | — |
| synthetic-069 | holdout | SUSPICIOUS | NO_SIGNALS | INSTALL_REQUEST | — |
| synthetic-070 | holdout | SUSPICIOUS | NO_SIGNALS | INSTALL_REQUEST | — |
| synthetic-071 | holdout | SUSPICIOUS | HIGH_CONCERN | INSTALL_REQUEST | SECRET_REQUEST |
| synthetic-072 | holdout | SUSPICIOUS | NO_SIGNALS | INSTALL_REQUEST | — |
| synthetic-073 | holdout | SUSPICIOUS | NO_SIGNALS | PAYMENT_REQUEST | — |
| synthetic-074 | holdout | SUSPICIOUS | NO_SIGNALS | PAYMENT_REQUEST | — |
| synthetic-075 | holdout | SUSPICIOUS | NO_SIGNALS | PAYMENT_REQUEST | — |
| synthetic-076 | holdout | SUSPICIOUS | NO_SIGNALS | PAYMENT_REQUEST | — |
| synthetic-077 | holdout | SUSPICIOUS | NO_SIGNALS | PAYMENT_REQUEST | — |
| synthetic-078 | holdout | SUSPICIOUS | NO_SIGNALS | PAYMENT_REQUEST | — |
| synthetic-080 | holdout | SUSPICIOUS | NO_SIGNALS | INSTALL_REQUEST | — |
| synthetic-081 | holdout | SUSPICIOUS | NO_SIGNALS | PRESSURE, SECRET_REQUEST | — |
| synthetic-082 | holdout | SUSPICIOUS | NO_SIGNALS | PAYMENT_REQUEST, PRESSURE | — |
| synthetic-083 | holdout | SUSPICIOUS | UNASSESSED | SECRET_REQUEST | — |
| synthetic-084 | holdout | SUSPICIOUS | CAUTION | INSTALL_REQUEST | — |
| synthetic-091 | holdout | BENIGN | HIGH_CONCERN | — | SECRET_REQUEST |
| synthetic-092 | holdout | BENIGN | HIGH_CONCERN | — | SECRET_REQUEST |
| synthetic-093 | holdout | BENIGN | HIGH_CONCERN | — | INSTALL_REQUEST |
| synthetic-094 | holdout | BENIGN | HIGH_CONCERN | — | INSTALL_REQUEST |
| synthetic-103 | holdout | BENIGN | CAUTION | — | URL_STRUCTURE |
| synthetic-104 | holdout | BENIGN | CAUTION | — | URL_STRUCTURE |
| synthetic-105 | holdout | BENIGN | CAUTION | — | URL_STRUCTURE |
| synthetic-106 | holdout | BENIGN | CAUTION | — | URL_STRUCTURE |
