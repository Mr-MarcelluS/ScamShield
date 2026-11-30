import copy
import json
import unittest
from datetime import date, timedelta
from pathlib import Path
from jsonschema import ValidationError
from scripts.validate_guidance import validate

ROOT = Path(__file__).resolve().parents[1]


class GuidanceSafetyTests(unittest.TestCase):
    def setUp(self):
        self.catalog = json.loads((ROOT / 'contracts/guidance.json').read_text())
        self.today = date(2026, 11, 30)

    def reviewed(self):
        self.catalog.update(status='reviewed', reviewer='Independent reviewer',
                            reviewedAt='2026-11-30', liveCheckedAt='2026-11-30')

    def test_all_81_combinations_and_draft_release_block(self):
        result = validate(self.catalog, self.today)
        self.assertEqual(result['combinations_checked'], 81)
        self.assertTrue(result['notice_required'])
        self.assertFalse(result['release_ready'])

    def test_exact_staleness_boundary(self):
        self.reviewed()
        self.assertTrue(validate(self.catalog, self.today + timedelta(days=90))['release_ready'])
        self.assertFalse(validate(self.catalog, self.today + timedelta(days=91))['release_ready'])

    def test_old_live_check_not_hidden_by_new_review_date(self):
        self.reviewed()
        self.catalog['liveCheckedAt'] = '2026-01-01'
        self.assertFalse(validate(self.catalog, self.today)['release_ready'])

    def test_financial_help_cannot_be_demoted(self):
        self.catalog['actions'][0]['priority'] = 10
        with self.assertRaisesRegex(ValueError, 'first'):
            validate(self.catalog, self.today)

    def test_financial_help_cannot_lose_destination(self):
        self.catalog['actions'][0]['destinations'] = ['tel:1930']
        with self.assertRaisesRegex(ValueError, 'destinations'):
            validate(self.catalog, self.today)

    def test_unknown_is_not_no(self):
        action = next(a for a in self.catalog['actions'] if a['id'] == 'clarify_exposure')
        action['trigger'] = 'paid_yes'
        with self.assertRaisesRegex(ValueError, 'Unexpected guidance'):
            validate(self.catalog, self.today)

    def test_private_parameters_and_host_spoofing_rejected(self):
        for uri in ['https://cybercrime.gov.in/?message=secret',
                    'https://cybercrime.gov.in.attacker.invalid/',
                    'https://cybercrime.gov.in/#private', 'tel:1930,1234',
                    'javascript:alert(1)']:
            with self.subTest(uri=uri):
                changed = copy.deepcopy(self.catalog)
                changed['actions'][0]['destinations'] = [uri]
                with self.assertRaises(ValidationError):
                    validate(changed, self.today)

    def test_duplicate_actions_rejected(self):
        self.catalog['actions'].append(copy.deepcopy(self.catalog['actions'][0]))
        with self.assertRaisesRegex(ValueError, 'Duplicate'):
            validate(self.catalog, self.today)

    def test_future_and_invalid_dates_rejected(self):
        self.catalog['reviewedAt'] = '2026-12-01'
        with self.assertRaisesRegex(ValueError, 'future'):
            validate(self.catalog, self.today)
        self.catalog['reviewedAt'] = '2026-02-30'
        with self.assertRaises(ValidationError):
            validate(self.catalog, self.today)

    def test_review_requires_identity_and_live_check(self):
        self.catalog['status'] = 'reviewed'
        with self.assertRaises(ValidationError):
            validate(self.catalog, self.today)
        self.reviewed()
        self.catalog['reviewer'] = ' '
        with self.assertRaisesRegex(ValueError, 'reviewer'):
            validate(self.catalog, self.today)

    def test_review_must_follow_live_check(self):
        self.reviewed()
        self.catalog['liveCheckedAt'] = '2026-12-01'
        with self.assertRaisesRegex(ValueError, 'follow'):
            validate(self.catalog, self.today)


if __name__ == '__main__':
    unittest.main()
