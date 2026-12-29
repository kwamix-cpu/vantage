"""Sends a beta's jars to the check-in server: send-beta.py <version> <folder with overglow-<version>+<mc>.jar>."""
import hashlib
import json
import os
import pathlib
import sys
import urllib.error
import urllib.parse
import urllib.request

PART = 1024 * 1024
version, folder = sys.argv[1], pathlib.Path(sys.argv[2])
server = os.environ.get("BETA_SERVER") or json.loads(pathlib.Path("roles.json").read_text())["presence"].rstrip("/")


def call(url, data=None, token=None):
    headers = {"User-Agent": "Vantage"}
    if token:
        headers["Authorization"] = "Bearer " + token
    if data is not None:
        headers["Content-Type"] = "application/octet-stream"
    try:
        with urllib.request.urlopen(urllib.request.Request(url, data=data, headers=headers), timeout=60) as r:
            return json.load(r)
    except urllib.error.HTTPError as e:
        sys.exit(f"{urllib.parse.urlsplit(url).path} said {e.code}: {e.read()[:300].decode(errors='replace')}")


def token():
    """GitHub's signed proof of which repo and workflow this is. It lasts a few minutes, so each jar gets a new one."""
    return call(os.environ["ACTIONS_ID_TOKEN_REQUEST_URL"] + "&audience=vantage-presence", token=os.environ["ACTIONS_ID_TOKEN_REQUEST_TOKEN"])["value"]


jars = {}
prefix = f"overglow-{version}+"
for jar in sorted(folder.glob(prefix + "*.jar")):
    mc, data, proof = jar.name[len(prefix):-len(".jar")], jar.read_bytes(), token()
    parts = [data[i:i + PART] for i in range(0, len(data), PART)]
    for i, part in enumerate(parts):
        call(f"{server}/beta/up?" + urllib.parse.urlencode({"v": version, "mc": mc, "i": i}), part, proof)
    jars[mc] = {"size": len(data), "sha": hashlib.sha256(data).hexdigest(), "parts": len(parts)}
    print(f"Sent {jar.name}: {len(data)} bytes in {len(parts)} parts")
if not jars:
    sys.exit("No jars to send")
notes = pathlib.Path(f".github/release-notes/v{version}.md")   # shown in the Update or Skip window
text = notes.read_text() if notes.exists() else ""
call(f"{server}/beta/publish", json.dumps({"v": version, "jars": jars, "notes": text}).encode(), token())
print(f"Testers can now get {version} from Check for updates")
