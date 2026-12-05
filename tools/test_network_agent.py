import argparse
import datetime as dt
import tempfile
import unittest
from pathlib import Path
from unittest.mock import MagicMock, patch
import network_agent as agent

class AgentTests(unittest.TestCase):
    def test_requires_consent_before_any_network_operation(self):
        with patch.object(agent, 'check') as check:
            with self.assertRaises(SystemExit):
                agent.run(argparse.Namespace(consent=False))
            check.assert_not_called()

    def test_offline_queue_preserves_times_and_expires_old_events(self):
        now = dt.datetime.now(dt.timezone.utc)
        current = {'eventId':'fresh', 'observedAt':now.isoformat()}
        old = {'eventId':'expired', 'observedAt':(now-dt.timedelta(days=2)).isoformat()}
        self.assertEqual(agent.recent([old,current],now),[current])
        with tempfile.TemporaryDirectory() as folder:
            path=Path(folder)/'queue.json'
            agent.store_queue(path,[current])
            self.assertEqual(agent.load_queue(path),[current])
            self.assertNotIn('token',path.read_text())

    def test_portal_redirect_is_not_connectivity_success(self):
        response=MagicMock()
        response.status=200
        response.geturl.return_value='https://portal.example/login'
        response.__enter__.return_value=response
        with patch.object(agent.urllib.request,'urlopen',return_value=response):
            self.assertFalse(agent.check(agent.TARGETS[0]))

    def test_probe_requires_expected_status(self):
        response=MagicMock()
        response.status=204
        response.geturl.return_value=agent.TARGETS[0]
        response.__enter__.return_value=response
        with patch.object(agent.urllib.request,'urlopen',return_value=response):
            self.assertTrue(agent.check(agent.TARGETS[0]))
            response.status=200
            self.assertFalse(agent.check(agent.TARGETS[0]))

if __name__=='__main__':
    unittest.main()
