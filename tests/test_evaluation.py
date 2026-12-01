import importlib.util
from pathlib import Path
import unittest

spec = importlib.util.spec_from_file_location('evaluation', Path(__file__).parents[1] / 'scripts/evaluate_rules.py')
evaluation = importlib.util.module_from_spec(spec)
spec.loader.exec_module(evaluation)

class WilsonReferenceTests(unittest.TestCase):
    def test_reference_binomial_intervals(self):
        self.assertEqual(evaluation.wilson(0, 10), [0, .2775])
        self.assertEqual(evaluation.wilson(10, 10), [.7225, 1])
        self.assertEqual(evaluation.wilson(5, 10), [.2366, .7634])

    def test_zero_denominator_is_not_perfect_precision(self):
        self.assertIsNone(evaluation.rate(0, 0)['value'])
        self.assertIsNone(evaluation.rate(0, 0)['wilson95'])
