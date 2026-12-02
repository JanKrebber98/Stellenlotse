"""Mock-Service für Projekt 8: nimmt weitergeleitete Webhooks an und scheitert absichtlich.

Simuliert einen unzuverlässigen externen Dienst (z. B. CRM oder Benachrichtigung):
- POST /applications  -> mit Wahrscheinlichkeit FAILURE_RATE: 503, sonst 201
- Wiederholungen mit demselben Idempotency-Key werden erkannt (200, nicht doppelt gespeichert)
- GET  /applications  -> alle angenommenen Einträge als JSON (zum Nachsehen)
- GET  /health        -> 200

Nur Python-Standardbibliothek, damit das Docker-Image ohne Installation auskommt.
Einstellungen über Umgebungsvariablen: PORT (Standard 8080), FAILURE_RATE (0.0 bis 1.0, Standard 0.5).
"""

import json
import os
import random
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = int(os.environ.get("PORT", "8080"))
FAILURE_RATE = float(os.environ.get("FAILURE_RATE", "0.5"))

# Angenommene Einträge, Schlüssel = Idempotency-Key. Der Lock schützt vor gleichzeitigem Zugriff,
# weil ThreadingHTTPServer jede Anfrage in einem eigenen Thread bearbeitet.
received: dict[str, dict] = {}
lock = threading.Lock()


class Handler(BaseHTTPRequestHandler):
    def _send_json(self, status: int, body: object) -> None:
        data = json.dumps(body, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self) -> None:
        if self.path == "/health":
            self._send_json(200, {"status": "ok", "failureRate": FAILURE_RATE})
        elif self.path == "/applications":
            with lock:
                self._send_json(200, list(received.values()))
        else:
            self._send_json(404, {"error": "unbekannter Pfad"})

    def do_POST(self) -> None:
        if self.path != "/applications":
            self._send_json(404, {"error": "unbekannter Pfad"})
            return

        length = int(self.headers.get("Content-Length", "0"))
        try:
            payload = json.loads(self.rfile.read(length) or b"null")
        except json.JSONDecodeError:
            self._send_json(400, {"error": "kein gültiges JSON"})
            return
        key = self.headers.get("Idempotency-Key")
        if not key or not isinstance(payload, dict):
            self._send_json(400, {"error": "Idempotency-Key und JSON-Objekt sind Pflicht"})
            return

        with lock:
            if key in received:
                # Wiederholung einer schon angenommenen Anfrage: nicht noch einmal speichern
                self._send_json(200, {"status": "duplicate", "key": key})
                return

        if random.random() < FAILURE_RATE:
            self._send_json(503, {"error": "zufälliger Fehler (Simulation)"})
            return

        with lock:
            received[key] = payload
        self._send_json(201, {"status": "created", "key": key})

    def log_message(self, fmt: str, *args: object) -> None:
        # Kurzes Log je Anfrage: Methode, Pfad, Status
        print(f"{self.command} {self.path} -> {args[1] if len(args) > 1 else ''}", flush=True)


if __name__ == "__main__":
    print(f"Mock-Service läuft auf Port {PORT}, FAILURE_RATE={FAILURE_RATE}", flush=True)
    ThreadingHTTPServer(("0.0.0.0", PORT), Handler).serve_forever()
