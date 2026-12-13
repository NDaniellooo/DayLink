#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Servidor ligero de señalización DayLink (Fase 7 — Wi-Fi a Wi-Fi, 0 dependencias externas).
Solo intercambia IP:puerto públicos (STUN) y tokens efímeros de sala entre amigos para iniciar
el túnel P2P directo. No procesa mundos de Minecraft ni guarda secretos.
Desplegable gratis o en cualquier VPS con: python3 daylink_signal_relay.py --port 8765
"""
from __future__ import annotations

import argparse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import threading
import time

ROOMS: dict[str, dict] = {}
LOCK = threading.Lock()
TTL_SECONDS = 300.0


def _prune() -> None:
    now = time.time()
    expired = [k for k, v in ROOMS.items() if now - float(v.get("ts", 0)) > TTL_SECONDS]
    for k in expired:
        ROOMS.pop(k, None)


class SignalHandler(BaseHTTPRequestHandler):
    def _send_json(self, code: int, data: dict) -> None:
        raw = json.dumps(data).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(raw)))
        self.end_headers()
        self.wfile.write(raw)

    def do_POST(self) -> None:
        length = int(self.headers.get("Content-Length") or 0)
        if length <= 0 or length > 8192:
            self._send_json(400, {"ok": False, "error": "invalid body"})
            return
        try:
            body = json.loads(self.rfile.read(length).decode("utf-8"))
        except Exception:
            self._send_json(400, {"ok": False, "error": "bad json"})
            return

        with LOCK:
            _prune()
            if self.path == "/v1/signal/offer":
                code = str(body.get("room_code") or "").strip()
                if not code:
                    self._send_json(400, {"ok": False, "error": "missing room_code"})
                    return
                ROOMS[code] = {
                    "host_ip": str(body.get("host_ip") or ""),
                    "host_port": int(body.get("host_port") or 0),
                    "room_token": str(body.get("room_token") or ""),
                    "ts": time.time(),
                }
                self._send_json(200, {"ok": True})
                return

            if self.path == "/v1/signal/resolve":
                code = str(body.get("room_code") or "").strip()
                entry = ROOMS.get(code)
                if not entry:
                    self._send_json(404, {"ok": False, "error": "not found"})
                    return
                self._send_json(200, {"ok": True, **entry})
                return

        self._send_json(404, {"ok": False, "error": "unknown endpoint"})

    def log_message(self, fmt: str, *args) -> None:
        return


def main() -> None:
    ap = argparse.ArgumentParser(description="DayLink P2P Signaling Server")
    ap.add_argument("--host", default="0.0.0.0")
    ap.add_argument("--port", type=int, default=8765)
    args = ap.parse_args()
    srv = ThreadingHTTPServer((args.host, args.port), SignalHandler)
    print(f"[DayLink Signal] Escuchando en http://{args.host}:{args.port} (coloca HTTPS proxy delante en producción)")
    srv.serve_forever()


if __name__ == "__main__":
    main()
