import unittest
from unittest.mock import Mock, patch

import session_affinity


class SessionAffinitySafetyTests(unittest.TestCase):
    def test_uncertain_lock_acquisition_attempts_cleanup_on_both_sessions(self):
        holder, challenger = Mock(pid=1), Mock(pid=2)
        holder.scalar.side_effect = [RuntimeError("response timed out"), "t"]
        challenger.scalar.return_value = "f"
        with patch.object(session_affinity, "Session", side_effect=[holder, challenger]), \
             patch.object(session_affinity, "inspect", side_effect=lambda session, _: session.pid):
            with self.assertRaises(RuntimeError):
                session_affinity.probe(["psql"], "makerverse")
        self.assertIn("pg_advisory_unlock", holder.scalar.call_args.args[0])
        self.assertIn("pg_advisory_unlock", challenger.scalar.call_args.args[0])
        holder.close.assert_called_once()
        challenger.close.assert_called_once()


if __name__ == "__main__":
    unittest.main()
