#!/usr/bin/env python3
"""Report frozen-rule results against provisional synthetic labels; never tune or certify release."""
import collections
import difflib
import sys
import hashlib
import json
import math
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CATEGORIES = ['SECRET_REQUEST', 'INSTALL_REQUEST', 'PAYMENT_REQUEST', 'PRESSURE', 'URL_STRUCTURE']

def wilson(success, count):
    if not count:
        return None
    z = 1.959963984540054
    p = success / count
    denominator = 1 + z*z/count
    centre = (p + z*z/(2*count)) / denominator
    margin = z*math.sqrt((p*(1-p) + z*z/(4*count))/count) / denominator
    return [round(max(0, centre-margin), 4), round(min(1, centre+margin), 4)]

def rate(numerator, denominator):
    return {'numerator': numerator, 'denominator': denominator,
            'value': round(numerator/denominator, 4) if denominator else None,
            'wilson95': wilson(numerator, denominator)}

def main():
    freeze = json.loads((ROOT/'evaluation/freeze.json').read_text())
    for path, expected in freeze['rulesSha256'].items():
        assert hashlib.sha256((ROOT/path).read_bytes()).hexdigest() == expected, 'Rules changed after freeze; use a new holdout/version, not this frozen result'
    dataset = ROOT/'evaluation/cases.jsonl'
    assert hashlib.sha256(dataset.read_bytes()).hexdigest() == freeze['datasetSha256'], 'Dataset changed after freeze'
    cases = [json.loads(line) for line in dataset.read_text().splitlines() if line]
    assert len(cases) >= 120 and len({c['id'] for c in cases}) == len(cases)
    normalized = [re.sub(r'\W+', '', c['text'].casefold()) for c in cases]
    assert len(set(normalized)) == len(normalized), 'Duplicate normalized message'
    family_splits = collections.defaultdict(set)
    for case in cases:
        family_splits[case['templateFamily']].add(case['split'])
        assert case['label'] in {'BENIGN','SUSPICIOUS','UNSUPPORTED'}
        assert set(case['expectedCategories']) <= set(CATEGORIES)
        assert case['annotationStatus'] == 'provisional_single_agent' and not case['reviewers']
    assert all(len(splits) == 1 for splits in family_splits.values()), 'Template family leaks across splits'
    similar = []
    for left in cases:
        if left['split'] != 'dev': continue
        for right in cases:
            if right['split'] != 'holdout': continue
            similarity = difflib.SequenceMatcher(None, left['text'].casefold(), right['text'].casefold()).ratio()
            if similarity >= .80: similar.append({'dev':left['id'],'holdout':right['id'],'similarity':round(similarity,4)})
    predictions = [json.loads(line) for line in (ROOT/'build/evaluation/predictions.jsonl').read_text().splitlines() if line]
    by_id = {p['id']: p for p in predictions}
    assert len(by_id) == len(predictions) and set(by_id) == {c['id'] for c in cases}
    assert all(p['rulesVersion'] == freeze['rulesVersion'] for p in predictions)
    report = {'datasetVersion': freeze['datasetVersion'], 'rulesVersion': freeze['rulesVersion'],
              'annotationStatus': freeze['annotationStatus'], 'independentReviewers': 0,
              'releaseAcceptance': False, 'nearDuplicateReviewFlags': similar, 'splits': {}, 'failures': []}
    for split in ['dev','holdout']:
        rows = [c for c in cases if c['split'] == split]
        assessed = [c for c in rows if c['label'] != 'UNSUPPORTED']
        suspicious = [c for c in assessed if c['label'] == 'SUSPICIOUS']
        high = [c for c in assessed if by_id[c['id']]['band'] == 'HIGH_CONCERN']
        flags = lambda c: by_id[c['id']]['band'] in {'HIGH_CONCERN','CAUTION'}
        confusion = collections.defaultdict(lambda: collections.Counter())
        for case in rows:
            p = by_id[case['id']]
            decision = 'ABSTAIN' if p['band'] == 'UNASSESSED' else ('FLAG' if flags(case) else 'NO_SIGNALS')
            confusion[case['label']][decision] += 1
            unexpected = ((case['label'] == 'SUSPICIOUS' and not flags(case)) or
                          (case['label'] == 'BENIGN' and flags(case)) or
                          (case['label'] == 'UNSUPPORTED' and p['band'] != 'UNASSESSED'))
            missing = sorted(set(case['expectedCategories']) - set(p['categories']))
            extra = sorted(set(p['categories']) - set(case['expectedCategories']))
            if unexpected or missing or extra:
                report['failures'].append({'id':case['id'],'split':split,'label':case['label'], 'band':p['band'],
                                           'decisionMismatch':unexpected,'missingCategories':missing,'extraCategories':extra})
        categories = {}
        for category in CATEGORIES:
            counts = dict.fromkeys(['tp','fp','tn','fn'],0)
            for case in assessed:
                actual = category in case['expectedCategories']
                predicted = category in by_id[case['id']]['categories']
                counts['tp' if actual and predicted else 'fn' if actual else 'fp' if predicted else 'tn'] += 1
            categories[category] = {**counts,'precision':rate(counts['tp'],counts['tp']+counts['fp']),
                                    'recall':rate(counts['tp'],counts['tp']+counts['fn'])}
        precision = rate(sum(c['label'] == 'SUSPICIOUS' for c in high),len(high))
        recall = rate(sum(flags(c) for c in suspicious),len(suspicious))
        report['splits'][split] = {'cases':len(rows),'assessable':len(assessed),'unsupported':len(rows)-len(assessed),
            'highConcernPrecision':precision,'suspiciousRecall':recall,
            'pointTargetsMet':precision['value'] is not None and precision['value'] >= .90 and recall['value'] is not None and recall['value'] >= .80,
            'coverage':dict(collections.Counter(by_id[c['id']]['coverage'] for c in rows)),
            'abstentions':sum(by_id[c['id']]['band']=='UNASSESSED' for c in rows),
            'confusion':dict(confusion),'categories':categories}
    output = ROOT/'evaluation/results.json'
    output.write_text(json.dumps(report,indent=2)+'\n')
    lines = ['# Provisional frozen-rule evaluation','',
        'These are single-agent synthetic labels, not independent two-person annotations or real-world validation. Release acceptance is **not satisfied**, regardless of point estimates. Rules were not changed after evaluating this holdout.','',
        '| Split | Cases | High-concern precision (95% Wilson) | Suspicious recall (95% Wilson) | Abstentions |',
        '|---|---:|---|---|---:|']
    def display(metric):
        if metric['value'] is None: return 'Not estimable (zero denominator)'
        lo,hi=metric['wilson95'];return f"{metric['numerator']}/{metric['denominator']} = {metric['value']:.3f} [{lo:.3f}, {hi:.3f}]"
    for split,result in report['splits'].items():
        lines.append(f"| {split} | {result['cases']} | {display(result['highConcernPrecision'])} | {display(result['suspiciousRecall'])} | {result['abstentions']} |")
    lines += ['', 'Unsupported cases are a separate class, never benign true negatives. Suspicious abstentions count as missed suspicious cases. Category metrics use assessable cases only. Wilson intervals reflect sample counts, not template correlation or annotation uncertainty.', '',
              'The 0.90 high-concern precision and 0.80 suspicious recall targets are reported as provisional point comparisons in results.json; they are not product claims. False positives on quoted warnings and structural URL examples, and missed paraphrases/obfuscation, must be disclosed. No sender authenticity or safety claim is justified.', '',
              '## Category confusion counts (held out)', '', '| Category | TP | FP | TN | FN | Precision | Recall |','|---|---:|---:|---:|---:|---|---|']
    for category,metric in report['splits']['holdout']['categories'].items():
        lines.append(f"| {category} | {metric['tp']} | {metric['fp']} | {metric['tn']} | {metric['fn']} | {display(metric['precision'])} | {display(metric['recall'])} |")
    lines += ['', '## Published discrepancies', '', '| Case | Split | Label | Output | Missing categories | Extra categories |','|---|---|---|---|---|---|']
    for f in report['failures']:
        lines.append(f"| {f['id']} | {f['split']} | {f['label']} | {f['band']} | {', '.join(f['missingCategories']) or '—'} | {', '.join(f['extraCategories']) or '—'} |")
    if similar: lines += ['', 'Near-duplicate review flags (not silently excluded): ' + json.dumps(similar)]
    (ROOT/'evaluation/results.md').write_text('\n'.join(lines)+'\n')
    print(json.dumps({'holdout':report['splits']['holdout'],'discrepancies':len(report['failures']),'releaseAcceptance':False},indent=2))

    if '--release-gate' in sys.argv:
        sys.exit(2 if not report['releaseAcceptance'] else 0)

if __name__ == '__main__':
    main()
