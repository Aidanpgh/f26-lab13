"""List the tool calls in a Claude Code session record (.jsonl), in order.

Usage: python3 scripts/session_actions.py <session.jsonl>
"""
import json
import sys


def short(text, n=100):
    text = " ".join(str(text).split())
    return text if len(text) <= n else text[: n - 3] + "..."


def result_text(content):
    if isinstance(content, list):
        content = "\n".join(c.get("text", "") for c in content if c.get("type") == "text")
    return str(content)


def main(path):
    entries = [json.loads(line) for line in open(path) if line.strip()]

    # Tool results, keyed by the tool call they answer.
    results = {}
    for e in entries:
        if e.get("type") != "user":
            continue
        content = e.get("message", {}).get("content")
        if isinstance(content, list):
            for item in content:
                if item.get("type") == "tool_result":
                    results[item["tool_use_id"]] = result_text(item.get("content", ""))

    n = 0
    for e in entries:
        msg = e.get("message", {})
        content = msg.get("content") if isinstance(msg, dict) else None
        if e.get("type") == "user":
            texts = [content] if isinstance(content, str) else [
                c.get("text", "") for c in (content or []) if c.get("type") == "text"]
            for t in texts:
                print(f"\n=== USER: {short(t, 120)}")
        elif e.get("type") == "assistant" and isinstance(content, list):
            for item in content:
                if item.get("type") == "text":
                    print(f"    (assistant says: {short(item['text'], 120)})")
                if item.get("type") != "tool_use":
                    continue
                n += 1
                name, inp = item["name"], item.get("input", {})
                if name == "Bash":
                    cmd = inp.get("command", "").splitlines() or [""]
                    print(f"{n:3}. Bash: {inp.get('description', '')}")
                    print(f"       $ {short(cmd[0], 140)}")
                    out = [l for l in results.get(item["id"], "(no result)").splitlines() if l.strip()]
                    for line in out[:2]:
                        print(f"       > {short(line, 140)}")
                elif "file_path" in inp:
                    print(f"{n:3}. {name}: {inp['file_path']}")
                else:
                    print(f"{n:3}. {name}: {short(json.dumps(inp), 120)}")


if __name__ == "__main__":
    main(sys.argv[1])
