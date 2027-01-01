"""区分系统没有交付回执和实验任务报错。"""
import unittest
from unittest.mock import patch

from probe import APP, invoke


class ProbeTests(unittest.TestCase):
    def test_missing_receipt(self):
        with patch("probe.subprocess.check_output", side_effect=[
            "/data/user/0/" + APP, "Broadcast completed: result=0\n"
        ]):
            with self.assertRaisesRegex(RuntimeError, "没有实验回执"):
                invoke()

    def test_receiver_error(self):
        with patch("probe.subprocess.check_output", side_effect=[
            "/data/user/0/" + APP, 'Broadcast completed: result=0, data="failed_IOException"'
        ]):
            with self.assertRaisesRegex(RuntimeError, "failed_IOException"):
                invoke()
