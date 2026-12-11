import hashlib
import json
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

LOCK = threading.Lock()
HEIGHT = 1
PREVIOUS_HASH = "0" * 64
DIFFICULTY_BITS = 8
REWARD = 50 * 100_000_000
NOTE = "QBTC testnet prototype"

def header(height, previous_hash, timestamp, bits, reward, nonce):
    return json.dumps({
        "coinbase_value": reward,
        "difficulty_bits": bits,
        "height": height,
        "note": NOTE,
        "nonce": nonce,
        "previous_hash": previous_hash,
        "timestamp": timestamp
    }, sort_keys=True, separators=(",", ":"))

def hash_header(data):
    first = hashlib.sha256(data.encode()).digest()
    return hashlib.sha256(first).hexdigest()

def meets_difficulty(digest, bits):
    if not 0 <= bits <= 256:
        return False
    value = int(digest, 16)
    return value < (1 << (256 - bits))

class Handler(BaseHTTPRequestHandler):
    def send_json(self, status, data):
        body = json.dumps(data).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        if self.path != "/api/template":
            return self.send_json(404, {"error": "Not found"})

        with LOCK:
            self.send_json(200, {
                "height": HEIGHT,
                "previous_hash": PREVIOUS_HASH,
                "timestamp": int(time.time()),
                "difficulty_bits": DIFFICULTY_BITS,
                "coinbase_value": REWARD
            })

    def do_POST(self):
        global HEIGHT, PREVIOUS_HASH

        if self.path != "/api/submit":
            return self.send_json(404, {"error": "Not found"})

        try:
            length = int(self.headers.get("Content-Length", "0"))
            if not 0 < length <= 4096:
                return self.send_json(400, {"error": "Invalid body size"})

            data = json.loads(self.rfile.read(length))
            nonce = int(data["nonce"])
            height = int(data["height"])
            timestamp = int(data["timestamp"])
            bits = int(data["difficulty_bits"])

            with LOCK:
                if height != HEIGHT:
                    return self.send_json(409, {"accepted": False, "error": "Stale height"})

                if bits != DIFFICULTY_BITS:
                    return self.send_json(400, {"accepted": False, "error": "Wrong difficulty"})

                candidate = header(
                    HEIGHT, PREVIOUS_HASH, timestamp, bits, REWARD, nonce
                )
                digest = hash_header(candidate)

                if not meets_difficulty(digest, bits):
                    return self.send_json(400, {
                        "accepted": False,
                        "error": "Insufficient proof of work",
                        "hash": digest
                    })

                PREVIOUS_HASH = digest
                HEIGHT += 1

            print("Accepted test block:", height, digest)
            return self.send_json(200, {
                "accepted": True,
                "height": height,
                "hash": digest
            })

        except Exception as exc:
            return self.send_json(400, {
                "accepted": False,
                "error": str(exc)
            })

    def log_message(self, fmt, *args):
        print(fmt % args)

if __name__ == "__main__":
    print("QBTC TEST NODE — http://127.0.0.1:8787")
    print("Difficulty:", DIFFICULTY_BITS, "leading zero bits")
    ThreadingHTTPServer(("127.0.0.1", 8787), Handler).serve_forever()
