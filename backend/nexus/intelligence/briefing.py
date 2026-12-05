"""Extractive briefings over synthetic inbox items. Never invoke this on device content."""

from collections import defaultdict


def summarize_topics(items: list[dict]) -> dict:
    """Group by classifier topic; retain the highest-ranked original title as a headline."""
    by_topic = defaultdict(list)
    for item in items:
        by_topic[item["category"]].append(item)
    groups = []
    for topic, members in by_topic.items():
        members.sort(key=lambda row: (row["score"], row["at"], row["id"]), reverse=True)
        lead = members[0]
        groups.append(
            {
                "category": topic,
                "headline": lead["title"],
                "count": len(members),
                "highestScore": lead["score"],
                "eventIds": [m["id"] for m in members],
            }
        )
    groups.sort(key=lambda group: (-group["highestScore"], group["category"]))
    return {
        "mode": "demo",
        "method": "classifier-topic/extractive-v1",
        "groups": groups,
    }
