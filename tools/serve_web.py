"""Serve the built Web payload locally with honest single-byte-range audio transport.

Standard-library-only, read-only static hosting with a same-origin /font-fallback/ proxy
that mirrors the production Cloudflare Worker font fallback; not a production deployment or build task.
Run: python tools/serve_web.py --directory build/tasks/_webApp_buildWasmJsAppWasmJsRelease
The default bind is loopback and the default port is 8081. No source/assets are modified.
"""
from __future__ import annotations

import argparse
from datetime import timezone
from email.utils import parsedate_to_datetime
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
import os
import re
import socket
from urllib.error import HTTPError, URLError
from urllib.parse import unquote, urlsplit
from urllib.request import Request, urlopen


class RangeRequestHandler(SimpleHTTPRequestHandler):
    protocol_version = 'HTTP/1.1'
    FALLBACK_PREFIX = '/font-fallback/'
    FALLBACK_PATH = re.compile(r'[A-Za-z0-9][A-Za-z0-9/_.-]*\.woff2')
    extensions_map = {
        **SimpleHTTPRequestHandler.extensions_map,
        '.wasm': 'application/wasm', '.mjs': 'text/javascript',
        '.ttf': 'font/ttf', '.woff2': 'font/woff2', '.mp3': 'audio/mpeg', '.wav': 'audio/wav',
    }

    def do_GET(self):
        if urlsplit(self.path).path.startswith(self.FALLBACK_PREFIX):
            self._serve_fallback_font(with_body=True)
            return
        super().do_GET()

    def do_HEAD(self):
        if urlsplit(self.path).path.startswith(self.FALLBACK_PREFIX):
            self._serve_fallback_font(with_body=False)
            return
        super().do_HEAD()

    def _serve_fallback_font(self, *, with_body):
        rel = unquote(urlsplit(self.path).path)[len(self.FALLBACK_PREFIX):]
        if (len(rel) > 256 or '..' in rel or '//' in rel
                or not self.FALLBACK_PATH.fullmatch(rel)):
            self.send_error(404, 'Font not found')
            return
        upstream_url = f'https://fonts.gstatic.com/s/{rel}'
        request = Request(upstream_url, headers={
            'User-Agent': self.headers.get('User-Agent', 'Mozilla/5.0'),
            'Accept': 'font/woff2,*/*;q=0.8',
        })
        try:
            with urlopen(request, timeout=20) as upstream:
                data = upstream.read()
        except (HTTPError, URLError, TimeoutError, OSError):
            self.send_error(502, 'Font fallback upstream unavailable')
            return
        self.send_response(200)
        self.send_header('Content-Type', 'font/woff2')
        self.send_header('Content-Length', str(len(data)))
        self.send_header('Cache-Control', 'public, max-age=31536000, immutable')
        self.end_headers()
        if with_body:
            try:
                self.wfile.write(data)
            except (BrokenPipeError, ConnectionResetError):
                pass

    def send_head(self):
        self._remaining = None
        root = Path(self.directory).resolve()
        path = Path(self.translate_path(self.path)).resolve()
        # Also reject a symlink resolving outside the served tree. Never list directories.
        if not path.is_relative_to(root):
            self.send_error(403, 'Outside static root')
            return None
        if path.is_dir():
            path = path / 'index.html'
        try:
            stream = path.open('rb')
        except (OSError, ValueError):
            self.send_error(404, 'File not found')
            return None
        try:
            stat = path.stat()
            size = stat.st_size
            etag = f'"{stat.st_mtime_ns:x}-{size:x}"'
            modified = self.date_time_string(stat.st_mtime)
            request_range = self.headers.get('Range')
            if_range = self.headers.get('If-Range')
            if request_range and if_range and if_range not in (etag, modified):
                request_range = None  # A stale validator receives the complete current representation.
            if not request_range:
                not_modified = self.headers.get('If-None-Match') == etag
                if not self.headers.get('If-None-Match') and self.headers.get('If-Modified-Since'):
                    try:
                        since = parsedate_to_datetime(self.headers['If-Modified-Since'])
                        if since.tzinfo is None:
                            since = since.replace(tzinfo=timezone.utc)
                        not_modified = int(stat.st_mtime) <= int(since.timestamp())
                    except (TypeError, ValueError, OverflowError):
                        pass
                if not_modified:
                    self.send_response(304)
                    self.send_header('ETag', etag)
                    self.send_header('Last-Modified', modified)
                    self.send_header('Accept-Ranges', 'bytes')
                    self.end_headers()
                    stream.close()
                    return None
            start, end = 0, size - 1
            partial_response = request_range is not None
            if partial_response:
                match = re.fullmatch(r'bytes=(\d*)-(\d*)', request_range.strip())
                valid = match is not None and size > 0
                if valid:
                    first, last = match.groups()
                    if not first and not last:
                        valid = False
                    elif not first:
                        suffix = int(last)
                        valid = suffix > 0
                        start = max(0, size - suffix)
                    else:
                        start = int(first)
                        end = min(int(last), size - 1) if last else size - 1
                        valid = 0 <= start <= end < size
                if not valid:
                    self.send_response(416)
                    self.send_header('Accept-Ranges', 'bytes')
                    self.send_header('Content-Range', f'bytes */{size}')
                    self.send_header('Content-Length', '0')
                    self.end_headers()
                    stream.close()
                    return None
            self.send_response(206 if partial_response else 200)
            self.send_header('Content-Type', self.guess_type(str(path)))
            self.send_header('Content-Length', str(max(0, end - start + 1)))
            self.send_header('Accept-Ranges', 'bytes')
            self.send_header('Last-Modified', modified)
            self.send_header('ETag', etag)
            self.send_header('Cache-Control', 'no-cache')
            if partial_response:
                self.send_header('Content-Range', f'bytes {start}-{end}/{size}')
            self.end_headers()
            stream.seek(start)
            self._remaining = max(0, end - start + 1)
            return stream
        except Exception:
            stream.close()
            raise

    def copyfile(self, source, outputfile):
        remaining = self._remaining
        try:
            while remaining:
                block = source.read(min(65536, remaining))
                if not block:
                    break
                outputfile.write(block)
                remaining -= len(block)
        except (BrokenPipeError, ConnectionResetError):
            # A browser can cancel/reload a media request; there is no server-side mutation.
            return


class ReleaseStaticServer(ThreadingHTTPServer):
    # Windows SO_REUSEADDR can silently share an occupied port with a stale server.
    # Keep the verification URL exclusive instead of announcing the wrong payload.
    allow_reuse_address = False

    def server_bind(self):
        if os.name == 'nt':
            self.socket.setsockopt(socket.SOL_SOCKET, socket.SO_EXCLUSIVEADDRUSE, 1)
        super().server_bind()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--directory', type=Path,
                        default=Path(__file__).resolve().parents[1] / 'build/tasks/_webApp_buildWasmJsAppWasmJsRelease')
    parser.add_argument('--bind', default='127.0.0.1')
    parser.add_argument('--port', type=int, default=8081)
    args = parser.parse_args()
    root = args.directory.resolve(strict=True)
    if not root.is_dir() or not (root / 'index.html').is_file():
        parser.error('The directory must be an actual built static payload containing index.html.')
    if not 1 <= args.port <= 65535:
        parser.error('The port must be in 1..65535.')
    with ReleaseStaticServer((args.bind, args.port), partial(RangeRequestHandler, directory=str(root))) as server:
        server.daemon_threads = True
        print(f'Serving frozen Web payload at http://{args.bind}:{args.port}/ ; root={root}; byte ranges enabled', flush=True)
        try:
            server.serve_forever()
        except KeyboardInterrupt:
            pass


if __name__ == '__main__':
    main()
