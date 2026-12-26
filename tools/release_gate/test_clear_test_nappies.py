"""scripts/clear-test-nappies.sh against a stand-in for the backend: what it asks for, and what it shows."""

import json
import os
import pathlib
import subprocess
import threading
import unittest
import urllib.parse
from http.server import BaseHTTPRequestHandler, HTTPServer

ROOT = pathlib.Path(__file__).resolve().parents[2]
E2E = ROOT / "app/src/androidTest/kotlin/com/alezenonos/nestbaby/sync/e2e/TwoPhoneSyncTest.kt"
PASSWORD = "not-a-real-password"


class ClearTestNappiesTest(unittest.TestCase):
    def run_script(self, deleted, left, sign_in=200):
        asked = []

        class Backend(BaseHTTPRequestHandler):
            def answer(self):
                path, _, query = self.path.partition("?")
                self.rfile.read(int(self.headers.get("Content-Length") or 0))
                asked.append((self.command, path, dict(urllib.parse.parse_qsl(query)), self.headers.get("Authorization")))
                signing_in = path == "/auth/v1/token"
                body = {"access_token": "signed-in"} if signing_in else deleted if self.command == "DELETE" else left
                self.send_response(sign_in if signing_in else 200)
                self.end_headers()
                self.wfile.write(json.dumps(body).encode())

            do_GET = do_POST = do_DELETE = answer

            def log_message(self, *_):
                pass

        server = HTTPServer(("127.0.0.1", 0), Backend)
        threading.Thread(target=server.serve_forever, daemon=True).start()
        self.addCleanup(server.server_close)
        self.addCleanup(server.shutdown)
        done = subprocess.run(
            [ROOT / "scripts/clear-test-nappies.sh"],
            env={
                "PATH": os.environ["PATH"],
                "no_proxy": "127.0.0.1",
                "SYNC_TEST_EMAIL_A": "a@example.com",
                "SYNC_TEST_PASSWORD_A": PASSWORD,
                "NESTBABY_SUPABASE_URL": f"http://127.0.0.1:{server.server_port}",
                "NESTBABY_SUPABASE_PUBLISHABLE_KEY": "key",
            },
            capture_output=True,
            text=True,
        )
        self.assertNotIn(PASSWORD, done.stdout + done.stderr)
        return done, asked

    def test_deletes_only_nappies_with_the_tests_own_note(self):
        done, asked = self.run_script(deleted=[{"id": "1"}], left=[])
        self.assertEqual(0, done.returncode, done.stderr)
        self.assertIn("deleted now: 1", done.stdout)
        method, path, query, signed_in = asked[1]
        self.assertEqual(("DELETE", "/rest/v1/entry", "Bearer signed-in"), (method, path, signed_in))
        self.assertEqual("eq.nappy", query["type"])
        note = query["details->>note"].removeprefix("eq.")
        self.assertIn(f'NAPPY_PHOTO_NOTE = "{note}"', E2E.read_text())
        self.assertNotIn("::warning::", done.stdout)

    def test_warns_about_a_nappy_photo_that_is_not_the_tests(self):
        done, _ = self.run_script(deleted=[], left=[{"id": "2"}])
        self.assertIn("::warning::The test family has 1 nappy photo(s)", done.stdout)

    def test_fails_when_it_cannot_sign_in(self):
        done, asked = self.run_script(deleted=[], left=[], sign_in=400)
        self.assertNotEqual(0, done.returncode)
        self.assertEqual(1, len(asked))


if __name__ == "__main__":
    unittest.main()
