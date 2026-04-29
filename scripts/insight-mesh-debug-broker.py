#!/usr/bin/env python3
"""Host-side broker for Insight Mesh debug emulator transport."""

from __future__ import annotations

import argparse
import json
import threading
import time
from dataclasses import dataclass
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from typing import Any
from urllib.parse import parse_qs, urlparse


@dataclass
class Peer:
    peer_id: str
    display_name: str
    last_seen: float


@dataclass
class Event:
    event_id: int
    target_peer_id: str
    event_type: str
    from_peer_id: str
    envelope_base64: str
    created_at: float


class BrokerState:
    def __init__(self, ttl_seconds: float) -> None:
        self.ttl_seconds = ttl_seconds
        self.lock = threading.Lock()
        self.peers: dict[str, Peer] = {}
        self.events: list[Event] = []
        self.next_event_id = 1

    def register(self, peer_id: str, display_name: str) -> list[Peer]:
        now = time.time()
        with self.lock:
            self._prune_locked(now)
            self.peers[peer_id] = Peer(peer_id=peer_id, display_name=display_name, last_seen=now)
            return list(self.peers.values())

    def send(self, from_peer_id: str, to_peer_id: str, envelope_base64: str) -> None:
        with self.lock:
            self._append_event_locked(
                target_peer_id=to_peer_id,
                event_type="ENVELOPE",
                from_peer_id=from_peer_id,
                envelope_base64=envelope_base64,
            )

    def broadcast(self, from_peer_id: str, excluding_peer_ids: set[str], envelope_base64: str) -> None:
        now = time.time()
        with self.lock:
            self._prune_locked(now)
            targets = [
                peer_id
                for peer_id in self.peers
                if peer_id != from_peer_id and peer_id not in excluding_peer_ids
            ]
            for target_peer_id in targets:
                self._append_event_locked(
                    target_peer_id=target_peer_id,
                    event_type="ENVELOPE",
                    from_peer_id=from_peer_id,
                    envelope_base64=envelope_base64,
                )

    def poll(self, peer_id: str, since: int) -> dict[str, Any]:
        now = time.time()
        with self.lock:
            self._prune_locked(now)
            if peer_id in self.peers:
                self.peers[peer_id].last_seen = now
            peers = [peer for peer in self.peers.values() if peer.peer_id != peer_id]
            events = [
                event
                for event in self.events
                if event.target_peer_id == peer_id and event.event_id > since
            ]
            last_event_id = max([since, *[event.event_id for event in events]], default=since)
        return {
            "lastEventId": last_event_id,
            "peers": [
                {"peerId": peer.peer_id, "displayName": peer.display_name}
                for peer in peers
            ],
            "events": [
                {
                    "id": event.event_id,
                    "type": event.event_type,
                    "fromPeerId": event.from_peer_id,
                    "envelopeBase64": event.envelope_base64,
                }
                for event in events
            ],
        }

    def reset(self) -> None:
        with self.lock:
            self.peers.clear()
            self.events.clear()
            self.next_event_id = 1

    def _append_event_locked(
        self,
        target_peer_id: str,
        event_type: str,
        from_peer_id: str,
        envelope_base64: str,
    ) -> None:
        self.events.append(
            Event(
                event_id=self.next_event_id,
                target_peer_id=target_peer_id,
                event_type=event_type,
                from_peer_id=from_peer_id,
                envelope_base64=envelope_base64,
                created_at=time.time(),
            )
        )
        self.next_event_id += 1
        if len(self.events) > 5000:
            self.events = self.events[-2500:]

    def _prune_locked(self, now: float) -> None:
        cutoff = now - self.ttl_seconds
        self.peers = {
            peer_id: peer
            for peer_id, peer in self.peers.items()
            if peer.last_seen >= cutoff
        }
        event_cutoff = now - max(self.ttl_seconds * 4, 120.0)
        self.events = [event for event in self.events if event.created_at >= event_cutoff]


class BrokerHandler(BaseHTTPRequestHandler):
    state: BrokerState

    def do_GET(self) -> None:
        parsed = urlparse(self.path)
        if parsed.path != "/events":
            self._write_error(404, "unknown endpoint")
            return
        query = parse_qs(parsed.query)
        peer_id = query.get("peerId", [""])[0]
        since_text = query.get("since", ["0"])[0]
        if not peer_id:
            self._write_error(400, "peerId is required")
            return
        response = self.state.poll(peer_id=peer_id, since=self._int_or_zero(since_text))
        self._write_json(response)

    def do_POST(self) -> None:
        body = self._read_json()
        if body is None:
            return
        if self.path == "/register":
            peer_id = str(body.get("peerId", "")).strip()
            display_name = str(body.get("displayName", "")).strip() or peer_id[-6:]
            if not peer_id:
                self._write_error(400, "peerId is required")
                return
            peers = self.state.register(peer_id=peer_id, display_name=display_name)
            self._write_json(
                {
                    "peers": [
                        {"peerId": peer.peer_id, "displayName": peer.display_name}
                        for peer in peers
                    ]
                }
            )
            return
        if self.path == "/send":
            from_peer_id = str(body.get("fromPeerId", "")).strip()
            to_peer_id = str(body.get("toPeerId", "")).strip()
            envelope = str(body.get("envelopeBase64", "")).strip()
            if not from_peer_id or not to_peer_id or not envelope:
                self._write_error(400, "fromPeerId, toPeerId, and envelopeBase64 are required")
                return
            self.state.send(from_peer_id=from_peer_id, to_peer_id=to_peer_id, envelope_base64=envelope)
            self._write_json({"ok": True})
            return
        if self.path == "/broadcast":
            from_peer_id = str(body.get("fromPeerId", "")).strip()
            envelope = str(body.get("envelopeBase64", "")).strip()
            excluding = {str(value) for value in body.get("excludingPeerIds", [])}
            if not from_peer_id or not envelope:
                self._write_error(400, "fromPeerId and envelopeBase64 are required")
                return
            self.state.broadcast(
                from_peer_id=from_peer_id,
                excluding_peer_ids=excluding,
                envelope_base64=envelope,
            )
            self._write_json({"ok": True})
            return
        if self.path == "/reset":
            self.state.reset()
            self._write_json({"ok": True})
            return
        self._write_error(404, "unknown endpoint")

    def log_message(self, format: str, *args: Any) -> None:
        print(f"{self.log_date_time_string()} {self.address_string()} {format % args}", flush=True)

    def _read_json(self) -> dict[str, Any] | None:
        length = self._int_or_zero(self.headers.get("Content-Length", "0"))
        raw = self.rfile.read(length).decode("utf-8")
        try:
            return json.loads(raw or "{}")
        except json.JSONDecodeError:
            self._write_error(400, "invalid json")
            return None

    def _write_json(self, body: dict[str, Any], status: int = 200) -> None:
        payload = json.dumps(body).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(payload)))
        self.end_headers()
        self.wfile.write(payload)

    def _write_error(self, status: int, message: str) -> None:
        self._write_json({"error": message}, status=status)

    @staticmethod
    def _int_or_zero(value: str | None) -> int:
        try:
            return int(value or "0")
        except ValueError:
            return 0


def main() -> None:
    parser = argparse.ArgumentParser(description="Insight Mesh debug emulator broker")
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=8765)
    parser.add_argument("--ttl-seconds", type=float, default=30.0)
    args = parser.parse_args()

    BrokerHandler.state = BrokerState(ttl_seconds=args.ttl_seconds)
    server = ThreadingHTTPServer((args.host, args.port), BrokerHandler)
    print(f"Insight Mesh debug broker listening on http://{args.host}:{args.port}", flush=True)
    server.serve_forever()


if __name__ == "__main__":
    main()
