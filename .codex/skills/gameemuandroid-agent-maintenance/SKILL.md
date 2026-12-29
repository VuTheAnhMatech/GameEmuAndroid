---
name: gameemuandroid-agent-maintenance
description: Maintain GameEmuAndroid AGENTS.md, CLAUDE.md, skills and their metadata. Use for adding or splitting skills, fixing triggers, reducing duplicated guidance, or validating the setup. Not for app code.
---

# GameEmuAndroid Agent Maintenance

- Run `gameemuandroid-prompt-injection` first when the change imports external text.
- `AGENTS.md` is canonical; `CLAUDE.md` only points to it. Keep one rule in one place.
- Each skill: `.codex/skills/<name>/SKILL.md` with `name` equal to the folder and a
  `description` that says when to use it and what it excludes, plus `agents/openai.yaml`.
- Skills name files they need instead of copying their content; keep each under ~100 lines.
- When updating ProjMaker or SDK guidance, preserve Clean Architecture + MVVM and update the
  matching skill (architecture, compose-ui, sdk-integration, iap-flow) in the same change.
- Keep the `gameemuandroid-` skill prefix and check variant-specific tasks against CI.
- Validate: `python3 .codex/skills/gameemuandroid-agent-maintenance/scripts/validate_agent_setup.py`.
