# Agent instructions

Read SPEC.md before making changes.

Follow the specification strictly.

Do not add features outside scope.

Prefer simple native Android solutions.

After implementation:
- run build
- run tests
- fix compilation issues

## Git workflow

Commit changes to Git throughout the implementation.

Requirements:
- make small, logical commits after completing meaningful units of work,
- use clear commit messages describing what was implemented or fixed,
- do not wait until the entire application is finished before committing,
- do not commit broken or obviously incomplete states unless necessary for recovery,
- preserve existing repository history,
- do not rewrite, squash, or force-push history unless explicitly instructed.

Before finishing:
- ensure all intended changes are committed,
- verify the working tree is clean.

## Agentic workflow

Do not commit to a large research or codebase exploration yourself - it will bloat your context.
Instead, use a dedicated subagent with GPT-5.6 Luna, to preserve your context and limit token cost.