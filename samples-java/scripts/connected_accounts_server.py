#!/usr/bin/env python3
"""Plays the merchant server for the sample app's Connected Accounts demo.

The app sends the SDK's code challenge and the account linking ID; this server turns them into a
session code with Affirm's OAuth endpoints, keeping the private key and refresh tokens on this
machine:

    AFFIRM_PUBLIC_KEY=... AFFIRM_PRIVATE_KEY=... python3 connected_accounts_server.py
    adb reverse tcp:8765 tcp:8765

Refresh tokens rotate on every exchange, and the lookup endpoint only returns the one issued when
the account was linked, so the latest token for each ID is kept in .connected_accounts_tokens.json
next to this script.
"""

import base64
import json
import os
import sys
import urllib.error
import urllib.request
from http.server import BaseHTTPRequestHandler, HTTPServer
from pathlib import Path

AFFIRM_URL = os.environ.get("AFFIRM_URL", "https://sandbox.affirm-stage.com")
PORT = int(os.environ.get("PORT", "8765"))
TOKENS_FILE = Path(__file__).with_name(".connected_accounts_tokens.json")

# Only HTTPS_PROXY and friends, not the macOS system proxy: a debugging proxy's root certificate
# is in the keychain, which Python doesn't read.
OPENER = urllib.request.build_opener(
    urllib.request.ProxyHandler(urllib.request.getproxies_environment()))


class AffirmError(Exception):
    def __init__(self, path, status, body):
        super().__init__(f"{path} returned {status}: {body}")
        self.status = status


def affirm_post(authorization, path, body):
    request = urllib.request.Request(
        AFFIRM_URL + path,
        data=json.dumps(body).encode(),
        headers={"Authorization": authorization, "Content-Type": "application/json"},
        method="POST",
    )
    print(f"--> POST {AFFIRM_URL}{path} {json.dumps(body)}", flush=True)
    try:
        with OPENER.open(request, timeout=15) as response:
            result = json.load(response)
            print(f"<-- {response.status} {json.dumps(result)}", flush=True)
            return result
    except urllib.error.HTTPError as e:
        error = e.read().decode(errors="replace")
        print(f"<-- {e.code} {error}", flush=True)
        raise AffirmError(path, e.code, error) from None


def load_tokens():
    try:
        return json.loads(TOKENS_FILE.read_text())
    except (FileNotFoundError, json.JSONDecodeError):
        return {}


def save_tokens(tokens):
    TOKENS_FILE.write_text(json.dumps(tokens, indent=2))


def access_token(authorization, public_key, account_linking_id):
    tokens = load_tokens()
    key = f"{public_key}:{account_linking_id}"
    stored = tokens.get(key)
    refresh_token = stored or affirm_post(
        authorization,
        "/api/pba/v1/oauth/token/lookup",
        {"id": account_linking_id, "type": "account_linking"},
    )["refresh_token"]
    try:
        token = affirm_post(
            authorization,
            "/api/pba/v1/oauth/token",
            {"grant_type": "refresh_token", "refresh_token": refresh_token},
        )
    except AffirmError:
        tokens.pop(key, None)
        save_tokens(tokens)
        if stored is None:
            raise
        # The stored token was revoked; fall back to the one from account linking.
        return access_token(authorization, public_key, account_linking_id)
    tokens[key] = token.get("refresh_token", refresh_token)
    save_tokens(tokens)
    return token["access_token"], "stored" if stored else "looked up"


def session_code(public_key, private_key, account_linking_id, code_challenge):
    authorization = "Basic " + base64.b64encode(f"{public_key}:{private_key}".encode()).decode()
    token, source = access_token(authorization, public_key, account_linking_id)
    code = affirm_post(
        authorization,
        "/api/pba/v1/oauth/session",
        {"access_token": token, "code_challenge": code_challenge},
    )["session_code"]
    return code, f"refresh token {source}"


class Handler(BaseHTTPRequestHandler):
    public_key = ""
    private_key = ""

    def do_POST(self):
        if self.path != "/session-code":
            self.reply(404, {"error": "not found"})
            return
        try:
            body = json.loads(self.rfile.read(int(self.headers.get("Content-Length", 0))))
            account_linking_id = body["account_linking_id"]
            code_challenge = body["code_challenge"]
        except (ValueError, KeyError, TypeError):
            self.reply(400, {"error": "send account_linking_id and code_challenge"})
            return
        if body.get("public_key") != self.public_key:
            self.reply(400, {"error": f"the server runs merchant {self.public_key}, "
                                      f"the app checks out with {body.get('public_key')}"})
            return
        try:
            code, detail = session_code(
                self.public_key, self.private_key, account_linking_id, code_challenge)
        except AffirmError as e:
            self.reply(502, {"error": str(e)})
            return
        except (OSError, KeyError, ValueError) as e:
            self.reply(502, {"error": f"{type(e).__name__}: {e}"})
            return
        self.reply(200, {"session_code": code, "detail": detail})

    def reply(self, status, body):
        data = json.dumps(body).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)


def main():
    Handler.public_key = os.environ.get("AFFIRM_PUBLIC_KEY", "")
    Handler.private_key = os.environ.get("AFFIRM_PRIVATE_KEY", "")
    if not Handler.public_key or not Handler.private_key:
        sys.exit("Set AFFIRM_PUBLIC_KEY and AFFIRM_PRIVATE_KEY")
    # One request at a time, so refresh token rotations don't overwrite each other.
    server = HTTPServer(("127.0.0.1", PORT), Handler)
    print(f"Merchant server for {Handler.public_key} on http://127.0.0.1:{PORT}, "
          f"Affirm at {AFFIRM_URL}")
    print(f"Run `adb reverse tcp:{PORT} tcp:{PORT}` so the app can reach it.")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass


if __name__ == "__main__":
    main()
