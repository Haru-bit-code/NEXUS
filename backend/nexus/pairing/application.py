import hashlib
import secrets
from typing import Protocol
from ..contracts import Envelope


class Mailboxes(Protocol):
    def allocate(self, address: str) -> bool: ...
    def read(self, address: str) -> dict | None: ...
    def store(self, address: str, envelope: Envelope) -> bool: ...
    def forget(self, address: str) -> None: ...


class Pairing:
    def __init__(self, boxes: Mailboxes):
        self.boxes = boxes

    @staticmethod
    def address(token: str) -> str:
        return hashlib.sha256(token.encode("ascii")).hexdigest()

    def create(self) -> dict | None:
        token = secrets.token_hex(32)
        return {"token": token} if self.boxes.allocate(self.address(token)) else None

    def read(self, token: str) -> dict | None:
        return self.boxes.read(self.address(token))

    def write(self, token: str, envelope: Envelope) -> bool:
        return self.boxes.store(self.address(token), envelope)

    def forget(self, token: str) -> None:
        self.boxes.forget(self.address(token))
