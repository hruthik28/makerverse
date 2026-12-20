import json
from pathlib import Path
import tempfile
import unittest

from followup import business_date, load_tracker, replay, append_event, status_report, schedule_config, TRACKER
from followup_drafts import render, write_drafts


class FollowupTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.events = self.root / 'events.jsonl'
        self.tracker = load_tracker()

    def append(self, action, payload, at='2026-12-21T12:00:00Z'):
        return append_event(self.tracker, self.events, 'visual-owner', action, payload, at)

    def test_all_requests_and_report(self):
        self.assertEqual(len(self.tracker['requests']), 18)
        report = status_report(self.tracker, replay(self.tracker, self.events), '2026-12-21')
        self.assertEqual(len(report['requests']), 18)
        self.assertEqual(report['overdue'], [])
        self.assertTrue(all(r['nextFollowUp'] is None for r in report['requests']))

    def test_business_days_and_holidays(self):
        self.assertEqual(business_date('2026-12-18', 5, []), '2026-12-25')
        self.assertEqual(business_date('2026-12-18', 5, ['2026-12-25']), '2026-12-28')

    def test_send_requires_authorization_and_followup_is_based_on_send(self):
        with self.assertRaises(ValueError):
            self.append('sent', dict(reference='message-1'))
        self.append('ready', dict(reference='draft-1'))
        self.append('sent', dict(reference='message-1', authorizationReference='owner-instruction'))
        row = next(r for r in replay(self.tracker, self.events) if r['id'] == 'visual-owner')
        self.assertEqual(row['nextFollowUp'], '2026-12-28')
        self.assertEqual(row['status'], 'SENT')

    def test_invalid_transition_and_tamper_fail_closed(self):
        with self.assertRaises(ValueError):
            self.append('acknowledge', dict(reference='ack-1'))
        self.append('ready', dict(reference='draft-1'))
        text = self.events.read_text(encoding='utf-8')
        self.events.write_text(text.replace('draft-1', 'changed'), encoding='utf-8')
        with self.assertRaises(ValueError):
            replay(self.tracker, self.events)

    def test_duplicate_submission_and_unverified_authentication_rejected(self):
        data = dict(bundle='bundle-1', manifestSha256='a' * 64)
        self.append('register-submission', data)
        with self.assertRaises(ValueError):
            self.append('register-submission', data)
        with self.assertRaises(ValueError):
            self.append('validate-submission', dict(manifestSha256='a' * 64, outcome='AUTHENTICATED'))

    def test_no_direct_gate_or_closure_promotion(self):
        for action in ('pass', 'approve', 'set-gate', 'close'):
            with self.assertRaises(ValueError):
                self.append(action, dict(reference='unverified'))

    def test_pause_reschedule_and_report(self):
        self.append('ready', dict(reference='draft-1'))
        self.append('sent', dict(reference='message-1', authorizationReference='instruction'))
        self.append('pause', dict(reference='pause-reason'), '2026-12-22T12:00:00Z')
        self.assertEqual(status_report(self.tracker, replay(self.tracker, self.events), '2027-01-05')['overdue'], [])
        self.append('reschedule', dict(date='2027-01-08', reference='schedule-review'), '2026-12-23T12:00:00Z')
        self.append('resume', dict(reference='resume-review'), '2026-12-24T12:00:00Z')
        report = status_report(self.tracker, replay(self.tracker, self.events), '2027-01-09')
        self.assertEqual(report['overdue'], ['visual-owner'])
        self.assertEqual(next(r for r in report['requests'] if r['id'] == 'visual-owner')['nextFollowUp'], '2027-01-08')

    def test_no_duplicate_across_requests_or_supplied_verification(self):
        payload = dict(bundle='docs/intake/submissions/test', manifestSha256='b' * 64)
        self.append('register-submission', payload)
        with self.assertRaises(ValueError):
            append_event(self.tracker, self.events, 'paper-owner', 'register-submission', payload,
                         '2026-12-21T12:00:00Z')
        with self.assertRaises(ValueError):
            self.append('validate-submission', dict(_verifiedResult={'state': 'AUTHENTICATED'}))

    def test_schedule_validation_and_chronology(self):
        bad = dict(self.tracker['schedule'], firstBusinessDays=11)
        with self.assertRaises(ValueError):
            schedule_config(bad)
        self.append('ready', dict(reference='draft'))
        with self.assertRaises(ValueError):
            self.append('pause', dict(reference='reason'), '2026-12-20T12:00:00Z')
        self.assertEqual(len(self.events.read_text(encoding='utf-8').splitlines()), 1)

    def test_drafts_cover_every_request_without_sending_or_overwriting(self):
        text = render(self.tracker)
        for row in self.tracker['requests']:
            self.assertIn('## ' + row['id'], text)
        out = self.root / 'drafts'
        self.assertEqual(write_drafts(self.tracker, out), 18)
        self.assertEqual(len(list(out.glob('*.md'))), 18)
        with self.assertRaises(FileExistsError):
            write_drafts(self.tracker, out)
        self.assertFalse(self.events.exists())

    def test_historical_view_and_escalation(self):
        self.append('ready', dict(reference='draft'))
        self.append('sent', dict(reference='sent', authorizationReference='approved'))
        rows = replay(self.tracker, self.events, '2026-12-20')
        self.assertEqual(next(r for r in rows if r['id'] == 'visual-owner')['status'], 'OWNER_DECISION_PENDING')
        report = status_report(self.tracker, replay(self.tracker, self.events), '2027-01-20')
        self.assertEqual(report['escalationCandidates'], ['visual-owner'])

    def test_baseline_cannot_be_replaced_and_report_matches_replay(self):
        altered = json.loads(TRACKER.read_text(encoding='utf-8'))
        altered['requests'].pop()
        path = self.root / 'altered.json'
        path.write_text(json.dumps(altered), encoding='utf-8')
        with self.assertRaises(ValueError):
            load_tracker(path)
        self.append('ready', dict(reference='draft'))
        self.append('sent', dict(reference='message', authorizationReference='approval',
                                 occurredAt='2026-12-20T10:00:00Z'))
        rows = replay(self.tracker, self.events)
        report = status_report(self.tracker, rows, '2026-12-29')
        self.assertEqual(report['requests'], rows)
        self.assertEqual(report['overdue'], ['visual-owner'])
        self.assertEqual(next(r for r in rows if r['id'] == 'visual-owner')['issuedAt'], '2026-12-20T10:00:00Z')

    def test_invalid_submission_cannot_validate_or_close(self):
        self.append('register-submission', dict(bundle='missing-bundle', manifestSha256='c' * 64))
        before = self.events.read_bytes()
        for action in ('validate-submission', 'close'):
            with self.assertRaises(ValueError):
                self.append(action, dict(manifestSha256='c' * 64, watch='missing-watch',
                                         watchSha256='d' * 64, decisionReference='unverified'))
        self.assertEqual(self.events.read_bytes(), before)


if __name__ == '__main__':
    unittest.main()
