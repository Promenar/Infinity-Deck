import unittest
from ecosystem_relay import batch, sanitize


class RelayTest(unittest.TestCase):
    def test_no_paths_no_free_text(self):
        self.assertEqual(sanitize([dict(action="wheel", ok=False, error="private", cwd="private", cc="private")]),
                         [dict(action="wheel", ok=False, error="unknown")])
        with self.assertRaises(ValueError):
            sanitize([dict(action="private", ok=True)])

    def test_no_commands(self):
        self.assertEqual(batch('["probe","probe","js_a"]'), ["probe", "js_a"])
        for sample in ('"probe"', '["probe", "id"]', '["probe;id"]', '{}', '["probe", 42]'):
            with self.assertRaises(ValueError):
                batch(sample)

    def test_partial_cleanup(self):
        import ecosystem_relay as relay
        from unittest.mock import Mock
        adb = Mock(side_effect=[OSError(), OSError(), None])
        with self.assertRaises(RuntimeError):
            relay.cleanup(adb, "tcp:19373", relay.HOSTS, b'fixture')
        self.assertEqual(adb.call_count, 3)
        adb.reset_mock(side_effect=True)
        relay.cleanup(adb, "tcp:19373", relay.HOSTS[:1], b'fixture')
        self.assertEqual(adb.call_count, 2)
        self.assertIn("cmp -s", adb.call_args.args[-1])
