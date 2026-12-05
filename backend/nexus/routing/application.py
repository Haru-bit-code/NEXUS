from ..contracts import Routed
from ..intelligence.classifier import Classifier
from .ports import EventSink, Inbox


class Router:
    def __init__(
        self,
        inbox: Inbox,
        sink: EventSink,
        classifier: Classifier,
        fixtures: list[dict],
    ):
        self.inbox = inbox
        self.sink = sink
        self.classifier = classifier
        self.fixtures = fixtures

    def replay(self) -> dict:
        inserted = 0
        for sample in self.fixtures:
            decision = self.classifier.decide(
                sample["title"] + " " + sample["preview"], sample["critical"]
            )
            event = Routed(
                version=1,
                eventId=sample["id"],
                category=decision.category,
                lane=decision.lane,
            )
            item = dict(
                sample,
                category=decision.category,
                score=decision.score,
                lane=decision.lane,
            )
            inserted += self.inbox.record(item, event)
        return {"mode": "demo", "inserted": inserted, "replayed": len(self.fixtures)}

    def dispatch(self) -> None:
        delivered = 0
        try:
            for event in self.inbox.pending():
                self.sink.accept(event)
                self.inbox.acknowledge(event["eventId"])
                delivered += 1
        except Exception:
            self.inbox.log(delivered, "retry")
            raise
        if delivered:
            self.inbox.log(delivered, "delivered")
