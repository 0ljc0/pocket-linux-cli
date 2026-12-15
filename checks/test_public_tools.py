"""Offline synthetic tests for source preparation tools (no real account data)."""
import hashlib
import importlib.util
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
SPEC = importlib.util.spec_from_file_location('runtime', ROOT / 'scripts/import_runtime.py')
RUNTIME = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(RUNTIME)


class ImportTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.base = Path(self.temp.name)
        self.target = self.base / 'target'
        self.target.mkdir()
        self.data = b'fake test resource'
        self.entry = {'path': 'assets/test.bin', 'sha256': hashlib.sha256(self.data).hexdigest(), 'size': len(self.data)}
        self.z = self.base / 'local.zip'

    def archive(self, data, name='app/assets/test.bin'):
        with zipfile.ZipFile(self.z, 'w') as z:
            z.writestr(name, data)
            z.writestr('app/private.key', b'synthetic data not allowed to be imported')

    def test_zip_import_ignores_extra_files(self):
        self.archive(self.data)
        with patch.object(RUNTIME, 'ROOT', self.target):
            RUNTIME.import_files(self.z, [self.entry])
        self.assertEqual((self.target / self.entry['path']).read_bytes(), self.data)
        self.assertFalse((self.target / 'private.key').exists())

    def test_bad_digest_preserves_destination(self):
        self.archive(b'x' * len(self.data))
        dst = self.target / self.entry['path']
        dst.parent.mkdir()
        dst.write_bytes(b'old')
        with patch.object(RUNTIME, 'ROOT', self.target), self.assertRaises(ValueError):
            RUNTIME.import_files(self.z, [self.entry])
        self.assertEqual(dst.read_bytes(), b'old')

    def test_missing_entry_rejected(self):
        self.archive(self.data, 'wrong/path')
        with patch.object(RUNTIME, 'ROOT', self.target), self.assertRaises(ValueError):
            RUNTIME.import_files(self.z, [self.entry])
        self.assertFalse((self.target / self.entry['path']).exists())

    def test_directory_import(self):
        src = self.base / 'local'
        f = src / self.entry['path']
        f.parent.mkdir(parents=True)
        f.write_bytes(self.data)
        with patch.object(RUNTIME, 'ROOT', self.target):
            RUNTIME.import_files(src, [self.entry])
        self.assertEqual((self.target / self.entry['path']).read_bytes(), self.data)


if __name__ == '__main__':
    unittest.main()
