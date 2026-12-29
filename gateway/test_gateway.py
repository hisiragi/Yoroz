import http.client
import json
import os
from pathlib import Path
import tempfile
import threading
import unittest
from unittest.mock import patch

import server


class GatewayTest(unittest.TestCase):
    def setUp(self):
        self.root = tempfile.TemporaryDirectory()
        self.addCleanup(self.root.cleanup)
        env = patch.dict(os.environ, YOROZ_TOKEN='x'*32, MODELS='test', EXPORT_DIR=self.root.name)
        env.start()
        self.addCleanup(env.stop)
        upstream = patch.object(server, 'generate', return_value=['# ', '本文'])
        upstream.start()
        self.addCleanup(upstream.stop)
        self.http = server.ThreadingHTTPServer(('127.0.0.1', 0), server.Handler)
        threading.Thread(target=self.http.serve_forever, daemon=True).start()
        self.addCleanup(self.http.server_close)
        self.addCleanup(self.http.shutdown)
        self.body = dict(botId='bot-1', runId='run-1', harness='BUILTIN', mode='GATEWAY',
                         model='test', messages=[dict(role='user', content='/save test')],
                         skills=['export-md'], webSearch=False)

    def post(self, body, path='/v1/runs', token='x'*32):
        client = http.client.HTTPConnection(*self.http.server_address, timeout=3)
        client.request('POST', path, json.dumps(body), {'Authorization': 'Bearer '+token})
        result = client.getresponse()
        return result.status, result.read().decode()

    def request_write(self):
        status, data = self.post(self.body)
        self.assertEqual(status, 200)
        events = [json.loads(line[6:]) for line in data.splitlines() if line]
        self.assertEqual([e['type'] for e in events], ['delta', 'delta', 'artifact', 'approval'])
        self.assertEqual(events[2]['file']['previewContent'], '# 本文')
        self.assertFalse(list(Path(self.root.name).rglob('*.md')))
        return events[-1]['request']

    def test_policy(self):
        self.assertEqual(self.post(self.body, token='bad')[0], 401)
        self.assertEqual(self.post(dict(self.body, skills=[]))[0], 403)
        self.assertEqual(self.post(dict(self.body, mode='SANDBOX'))[0], 422)
        self.assertEqual(self.post(dict(self.body, botId='../test'))[0], 422)

    def test_approval(self):
        req = dict(self.request_write(), decision='APPROVED_ONCE')
        path = '/v1/approvals'
        self.assertEqual(self.post(dict(req, botId='other'), path)[0], 400)
        self.assertEqual(self.post(req, path)[0], 200)
        self.assertEqual(self.post(req, path)[0], 200)
        self.assertEqual(self.post(dict(req, decision='DENIED'), path)[0], 400)
        self.assertEqual([p.read_text() for p in Path(self.root.name).rglob('*.md')], ['# 本文'])

    def test_deny(self):
        req = dict(self.request_write(), decision='DENIED')
        self.assertEqual(self.post(req, '/v1/approvals')[0], 200)
        self.assertFalse(list(Path(self.root.name).rglob('*.md')))

    def test_expired(self):
        req = dict(self.request_write(), decision='APPROVED_ONCE')
        with patch.object(server.time, 'time', return_value=server.time.time() + 301):
            self.assertEqual(self.post(req, '/v1/approvals')[0], 400)
        self.assertFalse(list(Path(self.root.name).rglob('*.md')))

    def test_normal_chat(self):
        body = dict(self.body, messages=[dict(role='user', content='test')])
        status, data = self.post(body)
        self.assertEqual(status, 200)
        self.assertTrue(data.endswith('data: [DONE]\n\n'))
        self.assertNotIn('approval', data)
