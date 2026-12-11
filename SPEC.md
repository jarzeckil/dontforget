# DontForget — MVP Implementation Specification

## Implemented product revision

A later product revision, based on feedback from using the MVP, extends this
specification. It adds weekly day selection, overdue recurring occurrences,
swipe-to-delete with recovery, widget appearance/completion settings, a Settings
screen, and an optional local end-of-day reminder (default time 22:00). These
local-only additions supersede the earlier non-goals for settings and
notifications; accounts, cloud sync, analytics, advertising and network access
remain out of scope.

## Plan widget revision

The agreed Plan widget (called "upcoming" in code) extends the Today-only rules
below. Add one separate, resizable rectangular widget with a scrollable list
grouped into Overdue, Today, and non-empty future date sections (Tomorrow, then
localized weekday/date).
Show all active overdue/today tasks and the nearest 10 future tasks, with no date
horizon. Keep only the oldest unfinished occurrence of each recurring series,
including across sections. Order tasks by date, creation time, then ID.

Tapping a whole row completes that occurrence, even before its scheduled date.
Briefly show completion feedback, then remove it and fill the available place.
Plan always hides completed tasks regardless of the Today widget preference.
Undo remains in the app; early completion preserves the original recurrence
schedule. Section headers and the background open the app's task list; + opens creation
with today's date. The header mirrors the Today widget (see the design revision
below): a "Plan" title and the same cookie-shaped + action, followed by the date
sections; the + stays in the header when the list is empty.
Use abbreviated localized weekdays and months for future dates, adding the year
only when it differs from today.
Reuse the existing task model, local storage, dynamic colors, and widget appearance.

## Clean design revision

This revision simplifies the visual language of every widget and the app. It
keeps dynamic Material You colors and the system light/dark theme.

Widgets (Today, Today square and Plan share one style):

- The header is the widget title in the dynamic primary color, with a
  cookie-shaped (scalloped) + action on the right. There is no decorative
  accent art, dash/dot separator or halo.
- Each task is a filled, fully rounded pill in a container tone, with bold
  task text and no checkbox or divider. Tapping a pill completes the task.
- A completed pill that is still visible, during completion feedback or when
  the "show completed" setting is on, keeps its pill and shows faded text.
- Plan date sections are small labels above their pills, aligned with the
  pill text.

App:

- One task list replaces the Today, Plan and Completed tabs; there is no bottom
  navigation. The screen header shows "Today" and the full date.
- The list has sections in this order: Overdue (labelled per original date in
  the error color), Today, Tomorrow, then each later date. The Today label is
  shown only when another section is present.
- Today keeps its completed occurrences in place, crossed out and faded, until
  the day ends. Other sections show only active tasks.
- Task rows are pills (large corner radius) with a round checkbox. Tapping a
  row edits it and swiping deletes it, with Undo.
- The "N active tasks" summary card and the dots beside section labels are
  removed.
- The top-end overflow menu opens Completed (history) and Settings, each as a
  screen with a back arrow.
- Every widget's background and section labels open this task list.

## 1. Product Overview

Build a minimal, privacy-focused Android todo application called **DontForget**.

The goal of the application is not to compete with full-featured task managers. The goal is to provide a beautiful, native-feeling **Material You daily task widget** for Pixel/GrapheneOS users.

Core idea:

> A user should be able to unlock their phone and immediately see what they need to do today, without opening an app, creating accounts, or sending data anywhere.

The widget is the primary product surface. The application exists mainly to manage the data behind the widget.

---

# 2. Product Principles

The application must prioritize:

- simplicity,
- privacy,
- offline-first operation,
- native Android experience,
- Pixel / Material You visual style.

The application must avoid unnecessary complexity.

---

# 3. Explicit Non-Goals (MVP)

Do NOT implement:

- user accounts,
- login,
- cloud synchronization,
- backend services,
- analytics,
- advertisements,
- external tracking SDKs,
- internet communication,
- collaboration,
- sharing,
- AI features,
- notifications,
- categories,
- tags,
- priorities,
- calendar integration,
- unnecessary settings.

---

# 4. Target Platform

Primary target device:

- Google Pixel 10
- Android 17
- GrapheneOS

Compatibility:

- Prefer Android 12+ compatibility.
- Material You support is more important than supporting old Android versions.

---

# 5. Technology Requirements

Use native Android development.

Required stack:

- Kotlin
- Jetpack Compose
- Material 3
- Jetpack Glance for widgets
- Room database
- DataStore only if preferences are required

Recommended architecture:

- simple MVVM architecture,
- clear separation between UI, data, and domain logic,
- avoid overengineering.

---

# 6. Application Features

## 6.1 Task Management

The user can:

- create tasks,
- view tasks,
- complete tasks,
- delete tasks,
- review completed tasks.

A task contains:

Required:

- title,
- date,
- completion status.

Optional:

- recurrence rule.

---

# 7. Task Model

Suggested model:

```
Task
----
id
title
date
completed
createdAt
completedAt
recurrenceRule
```

---

# 8. Dates

Tasks belong to specific days.

The main view and widget display only tasks assigned to the current day.

Example:

Task:

"Workout"

Date:

2026-08-30

It should not appear in the widget before that date.

---

# 9. Recurring Tasks

Support simple recurring tasks.

Required recurrence types:

- no recurrence,
- daily,
- every X days.

Examples:

Daily:

"Drink water"

Every 3 days:

"Gym"

Do not implement complex calendar recurrence rules.

Recommended behavior:

When a recurring task is completed:

- mark the current occurrence as completed,
- automatically create the next occurrence according to the recurrence rule.

Example:

A task:

"Gym"

Every 3 days

Completed on Monday.

Next occurrence:

Thursday.

---

# 10. Completed Tasks

Completed tasks should be stored in history.

The user should be able to review completed tasks inside the application.

Application view:

Completed tasks may appear visually crossed out.

Widget behavior:

Completed tasks disappear immediately.

The widget should only show active tasks.

---

# 11. Main Application UI

The application should be minimal.

Main screen:

```
Today

○ Task one
○ Task two
✓ Completed task

+

```

Requirements:

- show today's tasks,
- allow completing tasks,
- allow deleting tasks,
- provide button to add a task.

---

# 12. Creating Tasks

Task creation screen/form:

Required:

- title.

Optional:

- date,
- recurrence.

Defaults:

- date = today,
- recurrence = none.

The creation flow should be fast and simple.

---

# 13. Widget Requirements

The widget is the most important feature.

Use:

- Jetpack Glance,
- Material You styling,
- Android dynamic colors.

Design goals:

- similar visual language to Pixel widgets,
- rounded container,
- clean typography,
- minimal information density.

---

# 14. Widget Content

The widget displays:

```
Today

○ Task one
○ Task two
○ Task three
```

Only active tasks for the current day.

---

# 15. Widget Size

Initial implementation:

- 2x2 widget.

If technically reasonable, support resizing.

---

# 16. Widget Interactions

The widget must support:

## Completing tasks

User taps checkbox:

Flow:

```
Widget tap
↓
Update database
↓
Mark task completed
↓
Refresh widget
```

## Adding tasks

Widget should include an add action.

Example:

```
Today

○ Task one
○ Task two

+
```

The add action opens the task creation screen.

---

# 17. Widget Overflow

If more tasks exist than fit:

Preferred solution:

- implement scrollable widget if it can be done cleanly.

If scrolling creates excessive complexity:

- display a limited number of tasks,
- show an indicator that more tasks exist.

Example:

```
○ Task one
○ Task two
○ Task three

+3 more
```

---

# 18. Empty Widget State

When there are no tasks:

Do not show an empty list.

Show a friendly minimal state.

Example:

```
☀️

No tasks today
```

The exact wording can be adjusted.

---

# 19. Theme

The application should follow the system theme.

Support:

- light mode,
- dark mode.

Do not create a custom theme selector.

Use Android dynamic colors.

---

# 20. Privacy Requirements

Verify:

- no INTERNET permission,
- no external SDKs,
- no analytics,
- no network communication.

The app should work completely offline.

---

# 21. Testing Requirements

Before considering MVP complete:

Verify:

## Functional

- user can create tasks,
- user can edit/delete tasks,
- user can complete tasks,
- completed tasks appear in history,
- recurring tasks generate future occurrences,
- widget updates after changes,
- data survives app restart.

## Widget

- widget renders correctly,
- widget works on Pixel Launcher,
- widget works on GrapheneOS,
- widget respects dark/light mode,
- widget respects dynamic colors.

---

# 22. Repository Requirements

Create:

```
README.md
```

containing:

- project description,
- screenshots placeholder,
- build instructions,
- privacy statement.

The project should be suitable for public GitHub publication.

---

# 23. Implementation Guidance

Before coding:

1. Read this specification.
2. Create an implementation plan.
3. Verify architecture decisions.
4. Implement only the defined MVP.
5. Do not add features outside this specification.

The goal is not to create another Todoist.

The goal is to create the simplest possible beautiful private Material You daily widget application.
