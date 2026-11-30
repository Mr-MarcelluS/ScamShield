#!/usr/bin/env python3
"""Offline catalog preflight for #2. Not the Android router or a live-form test."""
import argparse
import itertools
import json
from datetime import date
from pathlib import Path
from jsonschema import Draft202012Validator, FormatChecker, ValidationError

ROOT = Path(__file__).resolve().parents[1]
KINDS = ('clicked', 'secret', 'installed', 'paid')
ANSWERS = ('YES', 'NO', 'UNKNOWN')


def select_actions(catalog, answers):
    """Evaluate catalog triggers to detect editorial changes that break routing."""
    predicates = {
        'always': True,
        'paid_yes': answers['paid'] == 'YES',
        'paid_not_yes': answers['paid'] != 'YES',
        'secret_yes': answers['secret'] == 'YES',
        'installed_yes': answers['installed'] == 'YES',
        'any_unknown': 'UNKNOWN' in answers.values(),
    }
    return sorted((a for a in catalog['actions'] if predicates[a['trigger']]),
                  key=lambda a: (a['priority'], a['id']))


def validate(catalog, today):
    schema = json.loads((ROOT / 'contracts/guidance.schema.json').read_text())
    Draft202012Validator(schema, format_checker=FormatChecker()).validate(catalog)
    reviewed = date.fromisoformat(catalog['reviewedAt'])
    if reviewed > today:
        raise ValueError('reviewedAt is in the future')
    if catalog['status'] == 'reviewed':
        if not catalog['reviewer'].strip():
            raise ValueError('A named reviewer is required')
        live = date.fromisoformat(catalog['liveCheckedAt'])
        if not live <= reviewed:
            raise ValueError('Review must follow the live check')
    actions = catalog['actions']
    ids = [a['id'] for a in actions]
    if len(ids) != len(set(ids)):
        raise ValueError('Duplicate action IDs')
    required = {'financial_loss', 'account_exposure', 'device_exposure',
                'verify_independently', 'suspected_communication',
                'clarify_exposure', 'other_cybercrime'}
    if set(ids) != required:
        raise ValueError('The version 1 safety action set changed; review the contract')
    for values in itertools.product(ANSWERS, repeat=4):
        answers = dict(zip(KINDS, values))
        selected = select_actions(catalog, answers)
        actual = [a['id'] for a in selected]
        expected = {'verify_independently', 'other_cybercrime'}
        if answers['paid'] == 'YES':
            expected.add('financial_loss')
            if actual[0] != 'financial_loss':
                raise ValueError('Financial-loss help must be first')
            if not {'tel:1930', 'https://cybercrime.gov.in/'} <= set(selected[0]['destinations']):
                raise ValueError('Financial-loss destinations missing')
        else:
            expected.add('suspected_communication')
        if answers['secret'] == 'YES':
            expected.add('account_exposure')
        if answers['installed'] == 'YES':
            expected.add('device_exposure')
        if 'UNKNOWN' in values:
            expected.add('clarify_exposure')
        if set(actual) != expected:
            raise ValueError(f'Unexpected guidance for {answers}')
    stale = (today - reviewed).days > 90
    if catalog['status'] == 'reviewed':
        stale = stale or (today - date.fromisoformat(catalog['liveCheckedAt'])).days > 90
    return {'combinations_checked': 81, 'review_age_days': (today - reviewed).days,
            'notice_required': stale or catalog['status'] != 'reviewed',
            'release_ready': not stale and catalog['status'] == 'reviewed',
            'limitation': 'Metadata and catalog checks cannot establish human review or live portal behavior.'}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--today', type=date.fromisoformat, required=True)
    parser.add_argument('--catalog', type=Path, default=ROOT / 'contracts/guidance.json')
    parser.add_argument('--require-release', action='store_true')
    args = parser.parse_args()
    try:
        result = validate(json.loads(args.catalog.read_text()), args.today)
    except (ValueError, OSError, ValidationError) as exc:
        parser.exit(1, f'Guidance validation failed: {exc}\n')
    print(json.dumps(result, indent=2))
    if args.require_release and not result['release_ready']:
        parser.exit(1, 'Guidance is draft or stale; release is blocked.\n')


if __name__ == '__main__':
    main()
