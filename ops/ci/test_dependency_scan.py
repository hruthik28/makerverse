"""Regression tests for dependency inventory parsing."""
import json
from pathlib import Path
import runpy
import tempfile
import unittest

scan = runpy.run_path(str(Path(__file__).with_name("scan-dependencies.py")))


class DependencyInventoryTest(unittest.TestCase):
    def make_inventory(self, directory, npm_entry, maven):
        root = Path(directory)
        (root / "frontend").mkdir()
        (root / "backend/target").mkdir(parents=True)
        (root / "frontend/package-lock.json").write_text(json.dumps({
            "lockfileVersion": 3, "packages": {"": {}, "node_modules/example": npm_entry}
        }), encoding="utf-8")
        (root / "backend/target/ci-dependencies.txt").write_text(maven, encoding="utf-8")
        return scan["inventory"](root)

    def test_includes_development_and_transitive_scopes(self):
        with tempfile.TemporaryDirectory() as directory:
            result = self.make_inventory(directory, {
                "version": "1.2.3", "dev": True, "resolved": "https://registry.npmjs.org/example/-/example-1.2.3.tgz"
            }, "   org.example:library:jar:1.0:test -- module example [auto]\n")
            self.assertEqual(result, [("Maven", "org.example:library", "1.0"), ("npm", "example", "1.2.3")])

    def test_rejects_non_public_npm_registry(self):
        with tempfile.TemporaryDirectory() as directory:
            with self.assertRaises(ValueError):
                self.make_inventory(directory, {
                    "version": "1.2.3", "resolved": "https://registry.example.org/package.tgz"
                }, "org.example:library:jar:1.0:compile")

    def test_rejects_empty_maven_inventory(self):
        with tempfile.TemporaryDirectory() as directory:
            with self.assertRaises(ValueError):
                self.make_inventory(directory, {
                    "version": "1.2.3", "resolved": "https://registry.npmjs.org/example.tgz"
                }, "No dependencies")


if __name__ == "__main__":
    unittest.main()
