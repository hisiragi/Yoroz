"""Single-owner Yoroz gateway. Bind locally behind an HTTPS tunnel."""
import hmac
import json
import os
from pathlib import Path
import re
import threading
import time
import uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.request import Request, build_opener, HTTPRedirectHandler
from urllib.parse import urlsplit

slots = threading.BoundedSemaphore(3)
lock = threading.Lock()
pending = {}
decisions = {}


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def generate(body):
    base = os.environ['MODEL_BASE'].rstrip('/')
    url = urlsplit(base)
    if url.scheme != 'https' and not (url.scheme == 'http' and url.hostname in ('localhost', '127.0.0.1', '::1')):
        raise ValueError('Invalid upstream')
    headers = {'Content-Type': 'application/json'}
    if os.getenv('MODEL_KEY'):
        headers['Authorization'] = 'Bearer ' + os.environ['MODEL_KEY']
    data = dict(model=body['model'], stream=True,
                messages=[dict(role='system', content=body['system'])] + body['messages'])
    req = Request(base + '/chat/completions', json.dumps(data).encode(), headers)
    with build_opener(NoRedirect()).open(req, timeout=40) as response:
        for line in response:
            if not line.startswith(b'data:'):
                continue
            data = line[5:].strip()
            if data == b'[DONE]':
                return
            for choice in json.loads(data)['choices']:
                if text := choice['delta'].get('content'):
                    yield text
    raise ValueError('Interrupted stream')


def clean():
    now = time.time() * 1000
    for items in (pending, decisions):
        for key in list(items):
            if items[key][0] <= now:
                del items[key]


def propose(body, text):
    key = str(uuid.uuid4())
    expiry = int(time.time() * 1000) + 300000
    bot = body['botId']
    run = body['runId']
    filename = f'{bot}/{key}.md'
    with lock:
        clean()
        pending[key] = (expiry, bot, run, text)
    return dict(approvalId=key, runId=run, botId=bot, botName=bot, toolName='export_markdown',
                commandSummary=f'{filename} を新規保存', argumentsJson=json.dumps(dict(path=filename)),
                riskLevel='HIGH', diffPreview=text, expiresAt=expiry)


def resolve(body):
    key, bot, run, decision = (body[k] for k in ('approvalId', 'botId', 'runId', 'decision'))
    with lock:
        clean()
        if key in decisions:
            expiry, owner, task, action, result = decisions[key]
            if (owner, task, action) != (bot, run, decision):
                raise ValueError()
            return result
        expiry, owner, task, text = pending[key]
        if (bot, run) != (owner, task):
            raise ValueError()
        if decision == 'DENIED':
            result = '保存を取り消しました'
        elif decision in ('APPROVED_ONCE', 'APPROVED_SESSION'):
            # Never grant authority over future writes, even for session requests.
            root = Path(os.environ.get('EXPORT_DIR', 'exports')).resolve()
            folder = root / bot
            folder.mkdir(parents=True, exist_ok=True, mode=0o700)
            if folder.resolve().parent != root or folder.is_symlink():
                raise ValueError()
            with (folder / (key + '.md')).open('x', encoding='utf-8') as f:
                f.write(text)
            result = f'{bot}/{key}.md に保存しました'
        else:
            raise ValueError()
        decisions[key] = (expiry, bot, run, decision, result)
        del pending[key]
        return result


class Handler(BaseHTTPRequestHandler):
    def authorized(self):
        if not hmac.compare_digest(self.headers.get('Authorization', '').encode(),
                                   ('Bearer ' + os.environ['YOROZ_TOKEN']).encode()):
            self.send_error(401)
            return False
        return True

    def reply(self, obj):
        data = json.dumps(obj).encode()
        self.send_response(200)
        self.send_header('Content-Type', 'application/json')
        self.send_header('Content-Length', str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if self.authorized():
            if self.path == '/health':
                self.reply({'ok': True})
            else:
                self.send_error(404)

    def event(self, obj):
        self.wfile.write(b'data: ' + json.dumps(obj, ensure_ascii=False).encode() + b'\n\n')
        self.wfile.flush()

    def do_POST(self):
        if not self.authorized():
            return
        self.connection.settimeout(45)
        try:
            size = int(self.headers['Content-Length'])
            if not 0 < size <= 1_000_000:
                raise ValueError()
            body = json.loads(self.rfile.read(size))
            if self.path == '/v1/approvals':
                self.reply({'result': resolve(body)})
                return
            if self.path != '/v1/runs':
                self.send_error(404)
                return
            if (body['mode'] != 'GATEWAY' or body['harness'] != 'BUILTIN' or body['webSearch']
                    or body['model'] not in os.environ['MODELS'].split(',')
                    or not re.fullmatch(r'[a-zA-Z0-9_-]{1,80}', body['botId'])
                    or not all(m['role'] in ('user', 'assistant') for m in body['messages'])):
                self.send_error(422)
                return
            export = body['messages'][-1]['content'].lstrip().startswith('/save ')
            if export and 'export-md' not in body['skills']:
                self.send_error(403)
                return
        except (KeyError, IndexError, ValueError, TypeError, OSError):
            self.send_error(400)
            return
        if not slots.acquire(blocking=False):
            self.send_error(429)
            return
        try:
            self.send_response(200)
            self.send_header('Content-Type', 'text/event-stream')
            self.send_header('Cache-Control', 'no-store')
            self.send_header('X-Accel-Buffering', 'no')
            self.end_headers()
            text = ''
            for part in generate(body):
                text += part
                if len(text.encode()) > 120000:
                    raise ValueError()
                self.event(dict(type='delta', text=part))
            if not text.strip():
                raise ValueError()
            if export:
                file = dict(id=body['runId'], fileName='report.md', mimeType='text/markdown',
                            type='MARKDOWN', sizeBytes=len(text.encode()), previewContent=text)
                self.event(dict(type='artifact', file=file))
                self.event(dict(type='approval', request=propose(body, text)))
            else:
                self.wfile.write(b'data: [DONE]\n\n')
        except (Exception,):
            # A closed response without a terminal event is a failed run.
            self.close_connection = True
        finally:
            slots.release()


if __name__ == '__main__':
    if len(os.environ['YOROZ_TOKEN']) < 32 or not os.environ['MODEL_BASE'] or not os.environ['MODELS']:
        raise SystemExit('Set a long random YOROZ_TOKEN, MODEL_BASE and MODELS')
    ThreadingHTTPServer(('127.0.0.1', 8787), Handler).serve_forever()
