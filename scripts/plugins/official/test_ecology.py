import unittest
import ecology


class UpgradeTest(unittest.TestCase):
    def test_block_unplanned_replacement(self):
        self.assertTrue(ecology.replaceable("science", "lib/arm64-v8a/libpymod_PIL._imaging.so"))
        self.assertFalse(ecology.replaceable("science", "lib/arm64-v8a/libpymod_numpy._x.so"))
        self.assertFalse(ecology.replaceable("developer", "lib/arm64-v8a/libdeckpriv_node.so"))
        self.assertTrue(ecology.replaceable("developer", "lib/arm64-v8a/libdeckcmd_node.so"))

    def test_reject_incomplete_baseline(self):
        with self.assertRaises(ValueError):
            ecology.validate_delta("science", {}, {})
