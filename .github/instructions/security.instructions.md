---
applyTo: "src/main/java/**/config/**/*.java,src/main/java/**/controller/*Auth*.java,src/main/java/**/controller/*Token*.java,src/main/java/**/service/*Token*.java,src/main/java/**/controller/AccountController.java,src/main/resources/application*.yml"
---

# Security-sensitive changes

Resolve references from the `account-service` project directory.
Read the security invariants in `CLAUDE.md`, the relevant flows in
`docs/DESIGN.md`, and the checklist in
`.claude/skills\secure-code-review\SKILL.md`.

For implementation tasks, use that checklist to assess the change while
following the shared development procedure. The review skill's read-only
restriction applies when performing a review, not when implementing a requested
feature. Matching a path does not automatically invoke a reviewer or prohibit
an explicitly requested implementation.

These patterns identify common security-sensitive files, not a complete
security boundary. Follow shared security rules for all affected code,
including account ownership and supporting services outside these paths.
