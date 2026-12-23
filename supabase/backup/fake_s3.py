"""A stand-in S3 server for photos.test.sh: the few calls photos.sh makes, over a folder per bucket.

Usage: fake_s3.py ROOT_FOLDER   (prints the port it listens on)

A file's modification time is its LastModified, so a test can age one with `touch`. The bucket called
`backup` refuses to delete or replace a file younger than 30 days, like the real one's lock rule.
"""
import datetime
import hashlib
import http.server
import pathlib
import sys
import time
import urllib.parse
from xml.sax.saxutils import escape

root = pathlib.Path(sys.argv[1])
LOCK_SECONDS = 30 * 24 * 3600


class Handler(http.server.BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, *args):
        pass

    def answer(self, status, body=b"", kind="application/xml", tag=None):
        self.send_response(status)
        self.send_header("Content-Type", kind)
        self.send_header("Content-Length", str(len(body)))
        if tag:
            self.send_header("ETag", f'"{tag}"')
        self.end_headers()
        self.wfile.write(body)

    def refuse(self, status, code):
        self.answer(status, f"<Error><Code>{code}</Code><Message>{code}</Message></Error>".encode())

    def file(self):
        return root / urllib.parse.unquote(urllib.parse.urlsplit(self.path).path).lstrip("/")

    def locked(self, file):
        bucket = file.relative_to(root).parts[0]
        return bucket == "backup" and file.exists() and time.time() - file.stat().st_mtime < LOCK_SECONDS

    def do_GET(self):
        query = urllib.parse.parse_qs(urllib.parse.urlsplit(self.path).query)
        if "list-type" not in query:
            if not self.file().is_file():
                return self.refuse(404, "NoSuchKey")
            data = self.file().read_bytes()
            return self.answer(200, data, "application/octet-stream", hashlib.md5(data).hexdigest())
        bucket = self.file()
        if not bucket.is_dir():
            return self.refuse(404, "NoSuchBucket")
        prefix = query.get("prefix", [""])[0]
        names = sorted(str(f.relative_to(bucket)) for f in bucket.rglob("*") if f.is_file())
        names = [n for n in names if n.startswith(prefix)]
        # Two to a page, so the script is tested with more than one page.
        start = int(query.get("continuation-token", ["0"])[0])
        rows = ""
        for name in names[start:start + 2]:
            stat = (bucket / name).stat()
            when = datetime.datetime.fromtimestamp(stat.st_mtime, datetime.timezone.utc)
            rows += (f"<Contents><Key>{escape(name)}</Key><Size>{stat.st_size}</Size>"
                     f"<LastModified>{when:%Y-%m-%dT%H:%M:%S.000Z}</LastModified></Contents>")
        more = start + 2 < len(names)
        token = f"<NextContinuationToken>{start + 2}</NextContinuationToken>" if more else ""
        self.answer(200, ('<ListBucketResult xmlns="http://s3.amazonaws.com/doc/2006-03-01/">'
                          f"<IsTruncated>{str(more).lower()}</IsTruncated>{token}{rows}"
                          "</ListBucketResult>").encode())

    def do_PUT(self):
        data = self.rfile.read(int(self.headers["Content-Length"]))
        if self.locked(self.file()):
            return self.refuse(403, "AccessDenied")
        self.file().parent.mkdir(parents=True, exist_ok=True)
        self.file().write_bytes(data)
        self.answer(200, tag=hashlib.md5(data).hexdigest())

    def do_DELETE(self):
        if self.locked(self.file()):
            return self.refuse(403, "AccessDenied")
        self.file().unlink(missing_ok=True)
        self.answer(204)


server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), Handler)
print(server.server_port, flush=True)
server.serve_forever()
