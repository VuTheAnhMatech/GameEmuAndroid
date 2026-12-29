"""Checks that AGENTS.md routing and the skill folders agree."""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[4]
SKILLS = ROOT / ".codex" / "skills"
errors = []

names = set()
for skill in sorted(p for p in SKILLS.iterdir() if p.is_dir()):
    doc = skill / "SKILL.md"
    if not doc.is_file():
        errors.append(f"{skill.name}: missing SKILL.md")
        continue
    front = re.match(r"---\n(.*?)\n---\n", doc.read_text(encoding="utf-8"), re.S)
    fields = dict(re.findall(r"^(\w+): (.+)$", front.group(1), re.M)) if front else {}
    if fields.get("name") != skill.name:
        errors.append(f"{skill.name}: frontmatter name must equal the folder name")
    if not fields.get("description"):
        errors.append(f"{skill.name}: missing description")
    if skill.name != "weekly-report" and not (skill / "agents" / "openai.yaml").is_file():
        errors.append(f"{skill.name}: missing agents/openai.yaml")
    names.add(skill.name)

prefix = next((n[: -len("-android")] for n in names if n.endswith("-android")), None)
for source in [ROOT / "AGENTS.md", ROOT / "CLAUDE.md", *SKILLS.glob("*/SKILL.md")]:
    if prefix and source.is_file():
        for ref in set(re.findall(rf"`({re.escape(prefix)}-[a-z-]+)`", source.read_text(encoding="utf-8"))):
            if ref not in names:
                errors.append(f"{source.relative_to(ROOT)}: references unknown skill {ref}")

if errors:
    print("Agent setup invalid:\n  " + "\n  ".join(errors))
    sys.exit(1)
print(f"Agent setup OK: {len(names)} skills.")
