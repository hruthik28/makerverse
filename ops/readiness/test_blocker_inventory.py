import importlib.util
from pathlib import Path
import unittest

spec = importlib.util.spec_from_file_location("inventory", Path(__file__).with_name("blocker_inventory.py"))
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


class InventoryTests(unittest.TestCase):
    def test_registry_coverage(self):
        data = module.inventory()
        self.assertGreater(len(data["blockers"]), 10)
        self.assertTrue(any(r["id"] == "paper-history" for r in data["blockers"]))

    def test_duplicate_fields_rejected(self):
        import json
        import tempfile
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "duplicate.json"
            path.write_text('{"id":1,"id":2}', encoding="utf-8")
            with self.assertRaises(ValueError):
                module.load(path)

    def test_unimplemented_and_applicability_are_separate(self):
        rows = {r["id"]: r for r in module.inventory()["blockers"]}
        for name in ("paper-runtime", "shared-assistance-implementation", "shared-workflow-implementation"):
            self.assertEqual(rows[name]["kind"], "local")
            self.assertTrue(rows[name]["autonomousClosure"])
            self.assertEqual(rows[name]["applicability"], "APPLICABLE")
            self.assertTrue(rows[name]["dependsOn"])
        self.assertEqual(rows["legacy-data"]["applicability"], "NOT_APPLICABLE")

    def test_evaluation_binding(self):
        import importlib.util
        spec = importlib.util.spec_from_file_location("eval", module.ROOT / "ops/readiness/evaluate.py")
        evaluator = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(evaluator)
        registry = module.load(module.ROOT / "ops/readiness/requirements.json")
        evaluation = dict(sourceIdentity=evaluator.source_identity(),
                          registrySha256=evaluator.registry_identity(registry), evaluatedAt="test",
                          gates=[dict(id=g["id"], kind=g["kind"], status="NOT_SATISFIED",
                                      dependencies=[]) for g in registry["gates"]])
        result = module.with_evaluation(module.inventory(), evaluation)
        self.assertTrue(all(r["evaluatorStatus"] == "NOT_SATISFIED" for r in result["blockers"]))
        evaluation["sourceIdentity"] = "invalid"
        with self.assertRaises(ValueError):
            module.with_evaluation(module.inventory(), evaluation)
