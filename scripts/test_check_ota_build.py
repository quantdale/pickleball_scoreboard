"""File-policy tests only; never package a real recovery file."""
import hashlib
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import check_ota_build as audit


class BuildEvidenceTest(unittest.TestCase):
    def setUp(self):
        self.root = Path(self.enterContext(tempfile.TemporaryDirectory())).resolve()

    def test_reads_only_allowlisted_hash_pinned_files(self):
        contents = {'firmware.bin': b'app fixture', 'bootloader.bin': b'boot fixture'}
        for name, data in contents.items():
            (self.root / name).write_bytes(data)
        (self.root / 'private-nvs.bin').write_bytes(b'private fixture')
        with (patch.object(audit, 'BASELINE_HASHES', {
                name: hashlib.sha256(data).hexdigest() for name, data in contents.items()}),
              patch.object(audit, 'digest', wraps=audit.digest) as digest):
            audit.verify_baseline(self.root)
            self.assertEqual({call.args[0].name for call in digest.call_args_list}, set(contents))
            (self.root / 'bootloader.bin').write_bytes(b'mismatch')
            with self.assertRaisesRegex(ValueError, 'bootloader.bin'):
                audit.verify_baseline(self.root)

    def test_output_must_be_fresh_and_outside_linked_checkouts(self):
        new = self.root / 'fresh'
        self.assertEqual(audit.fresh_output(new), new)
        with self.assertRaises(ValueError):
            audit.fresh_output(self.root)
        checkout = self.root / 'linked'
        checkout.mkdir()
        (checkout / '.git').write_text('gitdir: elsewhere')
        with self.assertRaisesRegex(ValueError, 'outside any checkout'):
            audit.fresh_output(checkout / 'new')


if __name__ == '__main__':
    unittest.main()
