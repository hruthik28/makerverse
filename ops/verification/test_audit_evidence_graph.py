import importlib.util
from pathlib import Path
import tempfile
import unittest

spec = importlib.util.spec_from_file_location("evidence_graph", Path(__file__).with_name("audit-evidence-graph.py"))
graph = importlib.util.module_from_spec(spec)
spec.loader.exec_module(graph)


class ArtifactReferenceTests(unittest.TestCase):
    def test_repository_and_manifest_relative_references(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory).resolve()
            manifest = root / "package" / "manifest.json"
            digest = "a" * 64
            self.assertEqual(graph.artifact_path(root, manifest, {"path": "shared.json", "sha256": digest}),
                             root / "shared.json")
            self.assertEqual(graph.artifact_path(root, manifest, {"file": "run.json", "sha256": digest}),
                             root / "package" / "run.json")

    def test_ambiguous_traversing_and_invalid_references_are_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory).resolve()
            manifest = root / "package" / "manifest.json"
            digest = "a" * 64
            for artifact in ({"path": "a", "file": "b", "sha256": digest},
                             {"file": "../outside", "sha256": digest},
                             {"path": str(root), "sha256": digest},
                             {"file": "run.json", "sha256": "bad"}, {}):
                with self.subTest(artifact=artifact), self.assertRaises(ValueError):
                    graph.artifact_path(root, manifest, artifact)

    def test_legacy_bare_path_resolves_existing_manifest_sibling(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory).resolve()
            manifest = root / "package" / "manifest.json"
            manifest.parent.mkdir()
            sibling = manifest.parent / "run.json"
            sibling.write_text("{}", encoding="utf-8")
            self.assertEqual(graph.artifact_path(root, manifest, {"path": "run.json", "sha256": "a" * 64}),
                             sibling)
