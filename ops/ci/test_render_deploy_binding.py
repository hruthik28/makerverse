import importlib.util
import os
from pathlib import Path
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location('render_deploy', Path(__file__).with_name('render-deploy.py'))
deploy = importlib.util.module_from_spec(spec)
spec.loader.exec_module(deploy)


class BindingTests(unittest.TestCase):
    def test_other_service_rejected_before_network(self):
        env = dict(RENDER_SERVICE_ID='srv-designated', MAKERVERSE_RELEASE_SERVICE_ID='srv-other',
                   CANDIDATE_IMAGE='ghcr.io/owner/repo@sha256:' + 'a' * 64)
        with patch.dict(os.environ, env, clear=True), patch.object(deploy, 'request') as network:
            with self.assertRaises(SystemExit):
                deploy.main()
            network.assert_not_called()


if __name__ == '__main__':
    unittest.main()
