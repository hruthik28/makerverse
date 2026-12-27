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
        env = dict(RENDER_DEPLOY_HOOK='https://api.render.com/deploy/srv-other?key=test',
                   RENDER_SERVICE_ID='srv-designated',
                   CANDIDATE_IMAGE='ghcr.io/owner/repo@sha256:' + 'a' * 64)
        with patch.dict(os.environ, env, clear=True), patch.object(deploy.urllib.request, 'build_opener') as network:
            with self.assertRaises(SystemExit):
                deploy.main()
            network.assert_not_called()


if __name__ == '__main__':
    unittest.main()
