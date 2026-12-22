import unittest

from audit_github_artifacts import download_location


class DownloadLocationTests(unittest.TestCase):
    def test_accepts_signed_https_storage(self):
        url = 'https://example.blob.core.windows.net/artifact?signature=example'
        self.assertEqual(download_location(url), url)

    def test_rejects_untrusted_or_credentialed_locations(self):
        for url in ('http://example.blob.core.windows.net/file', 'https://localhost/file',
                    'https://example.blob.core.windows.net.evil.invalid/file',
                    'https://user@example.blob.core.windows.net/file'):
            with self.subTest(url=url), self.assertRaises(ValueError):
                download_location(url)


if __name__ == '__main__':
    unittest.main()
