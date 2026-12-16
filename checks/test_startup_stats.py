import unittest
from startup_stats import newest


class DiagnosticTests(unittest.TestCase):
    event = ("run=1 scene=cold result=frame elapsed_ms=2478.576 proot=2 read=1 hit=1 qr=0\n"
             "  sha256=110.756 ms\n  to_chat_frame=2478.315 ms\n")

    def test_latest_only(self):
        group, values = newest("header\r\n" + self.event.replace("\n", "\r\n") +
                               self.event.replace("110.756", "998.123"))
        self.assertEqual((group, values), ("cold", {"sha256": 110.756, "to_chat_frame": 2478.315}))

    def test_new_failure_does_not_fall_back(self):
        self.assertEqual(newest(self.event.replace("frame ", "NET ") + self.event), ("cold_no_frame", {}))

    def test_resume(self):
        res = self.event.replace("cold", "resume").replace("2 read=1 hit=1", "0 read=0 hit=0")
        self.assertEqual(newest(res)[0], "resume")
        self.assertEqual(newest(res.replace("read=0", "read=1"))[0], "resume_other_path")

    def test_exclude_unrelated_paths(self):
        for a, b in (("cold", "first"), ("hit=1", "hit=0"), ("qr=0", "qr=1"), ("run=", "x="),
                     ("cold", "repair"), ("cold", "upgrade"), ("to_chat_frame", "to_opening")):
            self.assertEqual(newest(self.event.replace(a, b))[1], {})
