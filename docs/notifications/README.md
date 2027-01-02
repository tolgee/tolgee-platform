# Work notifications

Tolgee tells people what work waits for them: in the bell, in a summary email, and through comment
notifications. This page lists the decisions behind the feature. Each one says what we do, why, and
a case it solves. If you change one of them, read its "Why" first.

- Pitch: [#3292](https://github.com/tolgee/tolgee-platform/issues/3292). The pitch text is not updated. Where a decision differs from the pitch, this page wins, and the decision says so.
- **Team decision** marks a decision made in a team call. Change it only with the team. The others came from the developer and the design and plan reviews.

People in the examples: Anna manages projects, Tom and Eva translate and review, Jana translates German without review access, Rita may only review French, Marek imports keys.

## Scope and ground rules

### 1. The 7 problems of the pitch are the fixed base

- **Decision:** New strings, Changed source, Summary, Waiting translations, Suggestions, Mentions, Replies. Every part of the design must serve one of them. The Architecture tab of the analysis is only a reference.
- **Why:** It keeps the 3-week appetite. An idea that serves none of the 7 problems is cut.
- **Example:** "Language complete" and deadline reminders were proposed. They solve none of the 7 problems, so they are not built.

### 2. For everybody, self-hosted included (core, not EE)

- **Decision:** No plan checks. The feature lives in core.
- **Why:** The problems (not knowing about waiting work) exist in every project, free or paid.
- **Example:** A self-hosted team on the free version gets the bell, the summary and mentions like a cloud customer.

### 3. Built from `main`; the PoC code is not used

- **Decision:** We write our own code. We may borrow ideas from PoC #4051, not its code.
- **Why:** The PoC counts the operation instead of the result, sends from all branches, and stops at 100. Fixing it would cost more than writing the right model.
- **Example:** The PoC sends one notification for "batch clear translations" with the job's size. We count each cleared translation that is still empty when we check it.

### 4. UI components come from PR #4085, Tasks included

- **Decision:** The designer's prototype is the UI source. Its backend is not used. A new UI element reuses what Tolgee has, and #4085 is checked first. The global table, the project row and the ⚙ dialog include Tasks, so project mute and overrides also apply to task notifications. The Tasks row keeps its EE check. Account security does not change.
- **Why:** The design work is done and agreed. Rebuilding it costs time and opens new design questions. Leaving Tasks out of the dialog would change the agreed design.
- **Example:** Anna mutes the Docs project. She gets no work or task notifications from Docs. Security emails still come.

### 5. Tests first, small steps

- **Decision:** A failing test first, then the code. Each step is small and reviewed by hand before commit.
- **Why:** Counting has many edge cases (own changes, waits, audiences). A test per case shows the behavior and keeps it when the code changes.
- **Example:** "Anne edits key1, Bob edits it 1 second later" is a test with exact numbers for both people (decision 20).

### 6. Only the default branch sends work notifications

- **Decision:** Work in other branches is not counted, and that includes Comments. A branch merge counts like an import. Mentions and replies work in every branch: their link opens the key in its branch.
- **Why:** Work in a feature branch is not ready for translators yet. A mention or reply is a direct question, wherever it is.
- **Example:** A developer adds 50 keys in branch `checkout-v2`. Nobody is notified. When the branch is merged, the 50 keys count as new keys. A mention in that branch notifies at once. A plain comment there is not counted, because the link of a work notification opens the default branch.

## What counts as work

### 7. Notifications come from the resulting state, not from the operation

- **Decision:** We look at what the item is now, not at how it changed. A key without a translation is new work, however it got empty. Clear translations, restore keys and state changes create notifications, also for one translation or one key. **Team decision.**
- **Why:** People care about the work that waits for them, not about the tool that made it.
- **Example:** Tom clears the German translation of `cart.total` in the editor. Eva clears 200 German translations with a batch job. Both count as new keys for the German translators, because the translations are empty.

### 8. The number only grows

- **Decision:** The number does not go down when the work is done. We may add that later, after user feedback. **Team decision.** *Differs from the pitch.*
- **Why:** Going down needs to know who changed each translation last (decision 11). That is a lot of extra work for the first version.
- **Example:** Anna has "14 strings to check". Eva reviews 5 of them. Anna still sees 14. The link opens those 14 translations; the 5 that Eva reviewed are in the list as reviewed.

### 9. We count changes, not the state of the whole project

- **Decision:** Collect the changes, wait for automatic work, check the resulting state of each changed item, and add to the numbers. **Team decision.** *Differs from the pitch ("the job does not collect events").*
- **Why:** Counting a project's whole state on every run is heavy, and it cannot tell your own change from somebody else's.
- **Example:** In a project with 816k translations, a run that follows 40 saved strings reads those 40 items, not 816k.

### 10. A person never gets a notification about their own change

- **Decision:** The author of a change is skipped for it. "Tolgee AI" is nobody's own change (decision 15).
- **Why:** You know what you did. Telling you is spam.
- **Example:** Marek imports 40 keys. Everybody else gets "40 new keys". Marek doesn't.

### 11. No "last modified by" column and no table of last authors

- **Decision:** We don't store who changed each translation last. **Team decision.**
- **Why:** It would be written on every change, in a table of 3M+ rows a year. The only author we keep is `skipped_user_id` (decision 21), and only the notification job writes it.
- **Example:** A 1M-key import would write 1M "last author" values in the import transaction. With our design, the import writes one pending row.

### 12. One notification per person, project and kind; each item counts once

- **Decision:** A person has at most one open notification per (project, kind). Its number grows in place. An item (key, translation, suggestion) counts at most once per notification.
- **Why:** Anti-goal "spam". Also, "14 strings to check" must mean 14 translations, not 14 saves.
- **Example:** Anne edits key1 three times in an hour. Bob sees "1 string to check", not 3, and not three bell rows.

### 13. Four work kinds, one enum

- **Decision:** `NEW_KEYS`, `TRANSLATIONS_TO_CHECK`, `SUGGESTIONS` and `COMMENT_ADDED` are `NotificationType` values (`NotificationType.WORK_TYPES`). The first three have the same names as their settings groups; `COMMENT_ADDED` belongs to the `COMMENTS` group. Every new table calls the column `type`, like `notification.type`. The bell, the summary email and the settings call `TRANSLATIONS_TO_CHECK` "Strings to check" and `SUGGESTIONS` "Suggestions to decide". The code keeps the enum names.
- **Why:** One name everywhere in the code. Tables join on `type = type` with no mapping.
- **Example:** Without this, `notification_item.kind = 'TO_CHECK'` would need a mapping to `notification.type = 'TRANSLATIONS_TO_CHECK'`, and a new kind would need both changed.

### 14. Reasons for "strings to check", in a fixed order

- **Decision:** A translation counts once, under the first reason that fits:
  1. outdated;
  2. open QA issue (only where QA is on);
  3. low AI score;
  4. not reviewed: a non-empty translation in state `TRANSLATED`, in every project, whatever made it (a manual edit, an import or CLI push, the API, machine translation, an accepted suggestion, a branch merge, or a state set back from `REVIEWED`). The base language is left out of this reason: its changes are covered by "new keys" and by "outdated" in the other languages. **Team decision.**

  The bell row and the summary show the reasons: "14 strings to check: 6 outdated, 3 QA issues, 5 low score". `notification` and the summary counter both keep `reason_counts`.
- **Why:** One translation must not count twice when two reasons fit. The reasons tell the person what kind of work it is. A reviewer added to a new project must see the translations that wait for review from the first day. People who do not review can switch "Strings to check" off.
- **Example:** The base text changes, and the German translation becomes outdated. It also has a QA issue. It counts once, as "outdated". Anna saves 6 Spanish and German translations: their reviewers get "6 strings to check". Anna creates a key with English text only: they get "1 new key" and no string to check.

### 15. "Tolgee AI" makes auto-translations

- **Decision:** Every `AUTO_TRANSLATE` job gets the system actor `AI_TRANSLATOR`, shown as "Tolgee AI", whatever started it. Batch MT or pre-translate started by hand stays the starter's own change. **Team decision.**
- **Why:** The person who imported did not write those translations, and they need to check them. The activity log also gets cleaner.
- **Example:** Marek imports 40 keys, and auto-translate fills 80 translations. Marek gets no "new keys" (his own change), but he gets "80 strings to check", made by Tolgee AI. When Eva starts batch MT by hand, she gets nothing for it, because she chose to run it.

### 16. New keys and machine translation count separately

- **Decision:** A created or restored key always counts as a new key, even when MT filled all its translations. Those translations count again under "strings to check".
- **Why:** These are two kinds of work: the key exists (somebody may want to write the text by hand), and the machine text needs a check.
- **Example:** A key is created and auto-translated to German and French. Eva, who translates both, gets "1 new key" and "2 strings to check".

### 17. A cleared translation is checked when the job runs

- **Decision:** If it is still empty, it counts as a new key for the people of that language. If auto-translate filled it first, it counts as a string to check, made by Tolgee AI. Once counted, it stays counted.
- **Why:** We count the resulting state (decision 7). The state at the moment of the change is already old when the job runs.
- **Example:** Tom clears the German `cart.total`, and nothing else happens. At the next run it is empty, so German translators get "1 new key", but Tom doesn't. If auto-translate had filled it first, they would get "1 string to check" instead.

### 18. Who gets what, in which languages

- **Decision:**
  - **New keys**, and the reasons outdated, QA issue and low score: people with edit access in that language.
  - **Not reviewed:** people with review (state-edit) access in that language, also without edit access there.
  - **Suggestions:** people who can accept them (edit and review access), with the same check as the accept endpoint.
  - **Comments:** all the languages above (decision 53). View-only people get only mentions and replies.
  - **Languages:** with no setting, a person gets work in every language they can edit or review. A project's language choice narrows all of the above. The project dialog lists every language the person can edit or review.
  - One function, `WorkRecipient.languageIdsOf`, holds this rule for the count, the links (decision 44) and the summary.
- **Why:** The work goes to people who can do it, with no setup. A translation waiting for review must reach the reviewer of that language.
- **Example:** Jana translates German and cannot review. She gets "outdated" German translations, but not "not reviewed" ones. Rita may only review French: she gets French "not reviewed" items and French comments, but no new keys. Eva can edit German and French; in Docs she turns French off, so she gets only German work there.

## Counting each item once

### 19. The memory of counted items is shared, not stored per person

- **Decision:** `notification_item` keeps one row per item and audience, with the time it was last counted (`last_added_at`). A person has the item when that time is not before their notification's `started_at`.
- **Why:** A count goes to everybody in the audience at the same moment, so one time per item is enough. Per-person memory would store every item for every recipient.
- **Example:** A 1M-key import in a team of 20 people needs about 1M rows (about 170 MB, gone within 90 days), not about 20M per-person entries.

### 20. A change counts if at least one change by somebody else is in it

- **Decision:** In one run, all ready changes of an item are counted together. A person gets +1 when at least one of them is by somebody else and they don't have the item yet.
- **Why:** The person should know that somebody else touched the item. How changes are grouped into runs must not change the numbers.
- **Example:** Anne saves key1 at 10:00:00 and Bob saves it at 10:00:01, so the same run sees both changes. Anne gets +1 (Bob's change), Bob gets +1 (Anne's change), and Eva gets +1 once, not 2. Two separate runs would give the same numbers.

### 21. `skipped_user_id`: the author who still lacks the item

- **Decision:** After a count, the row stores the author when every ready change is by that one person (no Tolgee AI change) and they didn't have the item. Otherwise it stores null. A person whose ID is stored does not have the item. The column (and `skipped_summary_user_id`, decision 22) has no foreign key to `user_account`.
- **Why:** Without it, "you change an item, then somebody else changes it" was missed. The memory row looked newer than your notification, so you seemed to have the item. After a count, at most one person in the audience lacks the item, so one column is enough. Storing only an author who lacked the item stops a double count. No foreign key: Tolgee really deletes user rows, and a foreign key would need two more indexes on `notification_item` that every count would pay for. An old ID does no harm: that user is never a recipient again, and IDs are not reused.
- **Example:** Tom saves X at 10:01. Anna and Eva get +1, and Tom is stored. Eva saves X at 11:01. Tom gets +1, because he was stored. Eva already had X, so null is stored. If Tom saves X again later, nobody gets it twice.

### 22. A separate `skipped_summary_user_id`

- **Decision:** The summary has its own skipped column. It is compared with the counter's `since` instead of `started_at`.
- **Why:** The bell and the summary restart at different times. So a person can have an item in the bell and lack it in the summary. With one column, either the bell counts the item twice or the summary misses it.
- **Example:** Bob edits key1 at 09:00, and Anna gets +1 in both the bell and the summary. Her summary goes out at 09:30, and her bell stays open. At 10:00 Anna edits key1: in the bell she already has it (null), but in the summary she lacks it (Anna). At 10:30 Bob edits key1 again. The bell does not change, and the next summary gets +1. Both are right.

### 23. Audience: memory rows per group of people

- **Decision:** A memory row is `(project, type, item, language, audience)`. The audience is `EDIT`, `REVIEW`, `ACCEPT` or `WORK` (edit or review, for plain comments). The language is the item's language. A created or restored key has 0 (no language); a key that became new because one translation was cleared has that translation's language. A person has the item when any row whose audience includes them is new enough and does not name them as skipped.
- **Why:** One item can go to different people at different times. One row per item would hide the item from the people who never got it.
- **Example:** Tom saves X, and the reviewers get it as "not reviewed" (`REVIEW`). An hour later the base text changes, and X becomes outdated. Jana (edit, no review) gets +1 through the `EDIT` row. A reviewer with edit access already has X through the `REVIEW` row, so they don't get it twice. In the same way, French translators still get a key after its German translation was cleared.

### 24. Memory rows and bell rows are kept for 90 days

- **Decision:** A daily cleanup deletes memory rows older than 90 days, work notifications 90 days after they end, and other bell rows 90 days after their last update, read or not. Security notifications (password, MFA, passkey) are never deleted. One constant, `NotificationCleaner.MAX_AGE`, sets all three ages.
- **Why:** The links of old bell rows and summary emails read memory rows (decision 44), so memory rows must live as long as the bell rows. People come back to a row after a holiday. Security notifications are a record of account changes.
- **Example:** Anna leaves her notification open for 100 days. A change to an item counted 95 days ago adds +1 again. That fits "the number only grows" (decision 8).

### 25. The number is written once per run, then the bell reloads

- **Decision:** The run keeps each person's number and reason deltas in memory and writes them once, before commit, with a native upsert. After commit it sends one websocket event per changed person, with a flag that makes the bell reload its list.
- **Why:** A big run must not update the same notification row on every page. The existing event reloads the list only for a new notification, and the native SQL is not seen by JPA.
- **Example:** A run counts 5,000 translations for Anna. Her row is written once, not 5,000 times. Her open bell then shows the new number without a page reload.

## Collecting changes and running the job

### 26. Reuse batch jobs; no new queue

- **Decision:** A hidden `NOTIFICATION_WORK` job per project does the work. A hidden `NOTIFICATION_EMAIL` job sends emails.
- **Why:** Anti-goal: no new way to share work between nodes. Batch jobs already spread projects across nodes, recover a stopped pod's chunk and keep run history.
- **Example:** A pod stops in the middle of a run. The chunk's transaction rolls back, and `populateQueue` gives the chunk to another node within 60 s.

### 27. Pending changes are saved in the change's transaction, in the database

- **Decision:** A synchronous listener on `OnProjectActivityStoredEvent` writes `notification_pending_revision` in the same transaction as the change. It is not Redis, not `@Async`, and not after commit. It implements `BypassableActivityListener`, so test data seeding writes no rows.
- **Why:** The change and its pending row are saved together or not at all, so a stopped pod loses nothing. Redis is optional in Tolgee, and its write is not part of the transaction.
- **Example:** During a rolling update, a pod is killed 1 ms after Tom's save commits. The pending row is already in the database, and the sweeper starts the job on another pod.

### 28. Batch chunk revisions are skipped; one row for the merged revision

- **Decision:** The listener ignores revisions of batch job chunks. When the job ends, `OnBatchJobFinalized` writes one pending row for the merged revision.
- **Why:** `BatchJobActivityFinalizer` merges the chunk revisions into one and deletes the rest. Rows for them would point to deleted revisions.
- **Example:** A batch MT job of 10,000 translations runs in 100 chunks. There is one pending row, written when the job ends, not 100.

### 29. Only the sweeper starts the job

- **Decision:**
  - A scheduled sweeper with `LockingProvider` runs every 20 s.
  - It starts a project's job when the newest pending revision is at least 30 s old, or the oldest is at least 1 min old, or a waiting item is due.
  - No save writes to `batch_job`, and no debounce is used.
- **Why:**
  - Updating the project's job row on every save would lock it, and it can block batch finalization.
  - A sweeper was needed anyway, for lost starts and the 4-hour limit, so it became the only starter.
  - 30 s of quiet groups a burst of saves. 1 min stops someone who never pauses from delaying notifications forever. A run handles thousands of small revisions in a few seconds (decision 31), so a run every minute under steady edits costs little.
  - 20 s keeps the delay at 30–50 s after the last change. Because each run stops at its time budget, the interval also sets how fast a big backlog goes.
- **Example:** Tom saves 40 strings, one every few seconds, and then stops. One run starts 30–50 s after his last save. If he saves without a pause for 5 minutes, runs start every minute. A 1M-key import gets 10 s of work every pass, not every minute.

### 30. The batch debounce bug is fixed separately

- **Decision:** `tryDebounceJob` updates only `last_debouncing_event` and `debounce_duration_in_ms`, with `WHERE status = 'PENDING'`. When no row changes, it creates a new job.
- **Why:** It used to save the whole row, so a job that had just started could go back to `PENDING`. Our job does not use debounce. We fix the bug because we work in this area.
- **Example:** An auto-translate job starts on a node. At the same moment a new change debounces the same job and saves its old `PENDING` status over the new one. The running job then looks pending again. With the fix, the second change creates a new job.

### 31. One chunk is one transaction, with a project lock and a time budget

- **Decision:** The run takes `pg_try_advisory_xact_lock(hashtextextended('notification-work-' || projectId, 0))`, like `TagService`. It works page by page until its time budget is used up, then commits. Expansion gets at most 60% of the budget; the rest counts the items that are expanded, even when expansion is not finished, so steady changes cannot use up every run on expansion. Revisions that have no cursor yet are expanded together, one query for each page of their changed entities, so a burst of small edits and comments costs a few queries, not one per revision. A full page leaves a cursor on its last revision. A busy lock ends the chunk with no work. `NOTIFICATION_WORK` is not exclusive and runs as `JobCharacter.SLOW`. The budget is 10 s, or 2 s with `tolgee.batch.concurrency = 1`.
- **Why:** Counting reads and then writes `skipped_user_id`, so two runs for one project must never work at the same time. The budget limits how long the transaction holds row locks. The job must not block other jobs (anti-goal: no visible slowdown): the SLOW share (20% of slots while FAST work waits) is shared with MT, auto-translate, AI review and big QA jobs, so the budget limits how long a run holds a slot.
- **Example:** Two nodes start a run for the same project at the same moment. One gets the lock and counts. The other ends at once, and nothing is counted twice. A self-hosted instance with one batch slot makes a user's MT job wait at most 2 s behind a notification run.

### 32. A bad row is dropped and reported; no savepoints

- **Decision:**
  - A missing key, translation or suggestion means "not work", so the item is dropped.
  - When our Kotlin code throws for one item or revision, that row is deleted and the error goes to Sentry. The run goes on.
  - An SQL error fails the whole run. After a failed run, the sweeper waits 10 min for that project.
- **Why:** One bad row must not stop a project's notifications. Savepoints would make SQL errors local too, but they cost on every item. A repeated SQL error that stops a project's work notifications until it is fixed is an accepted risk: Sentry and the gauges show it, and no pending row is lost.
- **Example:** A translation has broken data, and our reason check throws. Only that translation is not notified. The other 999 items of the run are counted.

### 33. A deleted project gets no work notifications

- **Decision:** When a project is deleted (soft delete), its next work run deletes the project's pending rows and counts nothing. Its summary is not sent, and its summary counters are deleted. The bell list and the unread count leave out every notification of a deleted project, task notifications included.
- **Why:** Nobody can open the project anymore, and its data stays only until the hard delete. One bell row of a deleted project broke the whole bell list with `project_not_found`, also for task notifications on `main`.
- **Example:** Anna deletes the Docs project while 200 changes wait for a run. The run deletes the 200 pending rows. Eva's bell still opens, without the Docs rows, and her next summary has no Docs line.

### 34. Global gauges and counters, and analytics events

- **Decision:** `Metrics.kt` has three gauges with no project tag: the age of the oldest pending revision, the age of the most overdue item, and the number of pending revisions (`tolgee.notifications.pending.revisions`). The sweeper computes them on each pass and keeps them in memory. It logs the project ID when a threshold is passed. Counters: `tolgee.notifications.email` (tags `kind`: SUMMARY or the comment type, `outcome`: sent, skipped, failed, or throttled when the SMTP server answers 4xx to MAIL FROM, RCPT TO or DATA; the chunk then retries up to 8 times; retry n waits a random time between 2^(n-1) and 5·2^(n-1) seconds, so the range doubles each time and the last retry comes 4–21 minutes after the first try. `throttled` counts tries, not lost emails: every throttled try also goes to Sentry and leaves a FAILED chunk execution that is retried, so only a NOTIFICATION_EMAIL chunk that fails with no retry left marks a lost email. A 4xx in the SMTP greeting, such as too many connections, has no reply code in the exception and gets the default retries), `tolgee.notifications.work.ended` (tag `reason`: click or away) and `tolgee.notifications.work.dropped` (tag `stage`: revision, classify or count).
  - Only the pod that holds the sweeper lock updates the gauges; the other pods keep old values. Alerts on the gauges must use `max()` across pods.
  - PostHog events: `NOTIFICATION_OPENED` (webapp; `channel` bell with type, number and reasons, or email from a link with `notificationSource=email`), `NOTIFICATION_EMAIL_SENT` (`emailKind`, `frequency` for summaries, `notificationTypes`), `NOTIFICATION_SETTINGS_CHANGE` and `NOTIFICATION_SUMMARY_FREQUENCY_CHANGE` (`from`, `to`, `setBy` USER, or UNSUBSCRIBE_LINK with the optional `reason` and `otherText` of decision 61). The weekly release default and the weekly default of a new account (decision 45) send no event. Nobody can pick a frequency before the release, so a person's first frequency change with `from` WEEKLY changes one of these defaults.
- **Why:** A project tag would create one time series per project. A scrape must not run SQL. The events show if people open notifications and emails, and if they keep the summary that was turned on for them (review).
- **Example:** A repeated SQL error stops project 123. The "oldest pending revision" gauge grows past the alert threshold on the pod with the lock, `max()` shows it, and the log names project 123. 40 people turn off the weekly summary they got by default: their first `NOTIFICATION_SUMMARY_FREQUENCY_CHANGE` events have `from` WEEKLY and `to` OFF.

### 35. Notification jobs are hidden; failed ones too

- **Decision:** Notification jobs start with `isHidden = true`, like other automatic jobs. The current-jobs query, which shows failed hidden jobs, leaves out failed `NOTIFICATION_*` jobs. The job lists don't change otherwise. Jobs started by hand are never hidden.
- **Why:** A failed notification run is not something a project member did or can fix.
- **Example:** A notification run fails in Anna's project. Without this, every member would see a red failed job they never started.

### 36. The sweeper finds projects with a loose index scan

- **Decision:** A recursive query jumps over the `project_id` index to find the projects that have pending rows. Then it checks each project like the run does. Ended job waits come from the project's distinct `waiting_for_job_id` values.
- **Why:** The pending tables can hold millions of rows after a big import. The scan costs one index probe per project, not per row.
- **Example:** Project A has 1M items waiting for an MT job, and project B has 3 new changes. The sweeper does a few probes per project and starts B's job, without reading A's 1M rows.

## Waiting for automatic work

### 37. One wait rule: an item waits while a job that changes it is unfinished

- **Decision:** An item waits while an unfinished job of these types holds it. `AUTO_TRANSLATE`, `MACHINE_TRANSLATE`, `PRE_TRANSLATE_BT_TM` and `QA_CHECK` hold an item when its key and its language are both in the job. `AI_REVIEW` holds the translations in the job. `COPY_TRANSLATIONS`, `CLEAR_TRANSLATIONS`, `SET_TRANSLATIONS_STATE`, `DELETE_KEYS`, `HARD_DELETE_KEYS`, `RESTORE_KEYS` and `AI_REVIEW_DEMOTION` hold every item of their keys. A new key waits only for `DELETE_KEYS`, `HARD_DELETE_KEYS` and `RESTORE_KEYS`: the other jobs change only its translations, and New keys counts every new key (decision 16). Comment items never wait. A failed or cancelled job ends the wait like a finished one. The job's own changes are counted when it ends. `NotificationBusyTargets` maps every job type with an exhaustive `when`, so a new type does not compile until it says whether work waits for it.
- **Why:** Anti-goal: no notification about work that Tolgee will still change by itself. One rule for all job types also stops a double count of edits made during a clear or copy.
- **Example:** Marek imports 40 keys at 10:02 with auto-translate, QA and AI review on. The new keys count in the next run, without waiting for auto-translate. The 80 translations wait for auto-translate, then for QA and AI review, and count once, at about 10:09.

### 38. Waits end after 4 hours; flag waits back off

- **Decision:** When no job holds the key, an item waits while QA is stale (only where QA is on) or AI review is pending or re-review was requested. It is checked again after a quarter of its age (1 to 10 min). It is counted anyway 4 hours after this flag wait started (`flag_wait_since`). A job wait ends 4 hours after the item was created: its `recheck_after` is that time, and after it the item goes on to the flag check.
- **Why:** A flag can get stuck with no job to clear it. A big MT or QA job can run for hours with real providers, and people must not hear about the work only the next day (review). The back-off keeps rechecks cheap for items that wait long.
- **Example:** AI review stays `PENDING` because the AI provider is down. Eva's translation waits, then counts at 4 hours, so the work is not lost. A translation in a 6-hour MT job is counted after 4 hours, as it is then.

### 39. Waiting items are indexed, so a run reads only due items

- **Decision:** A job wait sets `waiting_for_job_id` and sets `recheck_after` to its 4-hour limit. A flag wait sets `recheck_after`. A new item gets `recheck_after = created_at`. Partial indexes start with `project_id`. A `waiting_for_job_id` with no job row counts as ended. There is no foreign key to `tolgee_batch_job`.
- **Why:** A run must not read the whole backlog to find the few items that are ready. `OldBatchJobCleaner` deletes finished jobs after 3 days, so a foreign key would break, and a missing job is an ended job.
- **Example:** 1M items wait for a long MT job. Each run reads only the 50 items whose recheck time passed. When the job ends, or 4 hours after the items came, the run finds them through `waiting_for_job_id` or `recheck_after`.

### 40. Busy targets are read without the cache

- **Decision:** Job targets come from `BatchJobTargetProvider.getTargetWithoutCaching`. They are turned into key IDs, `(keyId, languageId)` pairs or translation IDs, depending on the job type.
- **Why:** The chunk workers share a 512 MB target cache. Our reads must not push their targets out.
- **Example:** A run checks 30 unfinished jobs. The workers of those jobs keep their cached targets and don't read them from the database again.

## The bell

### 41. A notification ends on a click or after 30 minutes away from the web app

- **Decision:** A work notification ends when the person clicks it, or when they come back after at least 30 minutes without web activity (`tolgee.notifications.away-time-in-ms`). The next item opens a new notification. Only the web app reports activity: at most once a minute, and only from a visible tab. API, CLI and MCP calls are not activity, and neither is an administrator who acts as the user (the admin "log in as" feature).
- **Why:** A notification means "what happened while you were away". Once you have seen it or worked in the app, old items should not stay in the number. You can't see the bell from the CLI, and a background tab is not a person at work. Once a minute keeps the write load small.
- **Example:** Anna works until 12:00 and comes back at 13:00. Her "8 strings to check" ends. A change at 13:05 starts a new notification at 1. Marek uses only the CLI: his notification keeps growing, and an administrator who opens his account to help him does not end it.

### 42. Ended notifications stay in the bell

- **Decision:** A click or coming back after time away ends a work notification, but the row stays in the bell as read history. Only the daily cleanup deletes it (decision 24). New work starts a new row.
- **Why:** People open a notification and get interrupted, or only look at what is new. They must be able to find the row again later.
- **Example:** Anna clicks "150 new keys", gets a call and works on something else. In the afternoon she opens the bell, finds the same row below the newer ones, and clicks it again.

### 43. A growing notification moves to the top and becomes unread

- **Decision:** The bell list is sorted by `updated_at` desc, then `id`, and its cursor pages on `updated_at`.
- **Why:** New work must be easy to see, even when the notification started days ago.
- **Example:** Anna's "new keys" started on Monday. On Wednesday it grows from 3 to 7. It moves above Tuesday's comment and shows as unread.
- **Row:** A work row shows the project name in dark text, and flags of the languages of its counted items (at most 4, then "+N"; a tooltip gives the name and tag). When one reason covers every item of a row, the bell and the summary email show it without a number, because the count line already gives it. New keys have no flags: `WorkNotificationKeys.getFlagLanguageIds` leaves them out on purpose, even the ones that keep a language (decision 23). It reads the language stored on each memory row, with the same window and the same language filter as the key list of decision 44.

### 44. Links open the counted keys with a pre-filter

- **Decision:** One Kotlin object, `WorkNotificationLink`, builds the Translations link of each work line, for the bell and for the summary email. The bell gets it as `link` in the notification model.
  - The selected languages are the base language first, then the languages of the notification's flags. People need the source text to check or translate. A notification without flags, like new keys, selects the person's work languages, and so does the summary email.
  - **The bell** opens `?notification=<id>` for every work type. The server finds the keys this notification counted for the person: memory rows of its project and type with `last_added_at` from `started_at` to `ended_at`, not skipped for the person, in the person's audience and languages. The rule of decision 18 runs in that SQL, and the query returns only distinct key IDs. It writes them into a temporary table for the request, with no limit on the number of keys. The banner shows the notification's line, for example "14 strings to check: 6 outdated, 8 QA issues". Another person's notification shows no keys, and the banner says "This notification is not available to you".
  - **The summary email** opens `?summaryFrom=<since>&summaryTo=<R>&summaryType=<type>`: the keys of the memory rows of that type in the project with `last_added_at` from the counter's `since` to R (the time the email was built), not skipped for the person (`skipped_summary_user_id`), in the person's audience and languages. A link without `summaryType` opens new keys.
- **Why:** The reviews showed that filters by state showed more strings than the notification counted, and had no banner. The pre-filter shows only what the notification is about. The summary email has no notification row, so it uses its counter's time window. Building the link in one place keeps the bell and the email the same.
- **Accepted:** A link shows fewer keys the later it is opened. After the notification ends or the summary resets, the same item can be counted again (its `last_added_at` moves), and the daily cleanup deletes memory rows after 90 days (decision 24). The keys stay in the list after the work is done, for example after a review.
- **Example:** Eva's summary says "10,000 new keys" in project Shop. The link opens Translations with the keys of the NEW_KEYS memory rows from 08:00 yesterday to 08:00 today. The view loads the first page and the rest while she scrolls. Her "14 strings to check" with German and French flags opens the keys of those 14 translations in English, German and French, with the banner on top. If all 14 are German, French is not selected.

## Summary email

### 45. Five options, in the person's time zone

- **Decision:** Every hour, 3 times a day (8:00, 12:00, 16:00), every day at 8:00, every Monday at 8:00, or Never. Never is the default for accounts that existed before the release, and a new account starts with every Monday. It goes out only when it has content. Each line opens the work in the app. **Team decision.**
- **Why:** People want one summary, not an email per change (problem "Summary"). Active managers want it often, occasional ones weekly. The weekly default for recently active people brings them back to work that waits (review).
- **Release default:** Once, when the feature is deployed, a Liquibase changeset (`summaryDefaultWeekly.sql`) turns on a weekly summary for people who did that work in the last 6 months: translating or reviewing turns on Strings to check, accepting or declining suggestions turns on Suggestions to decide, and creating or importing keys turns on New keys. It skips people who already chose a frequency, and keeps Email switches that already exist. It runs only once. An account created later starts with a weekly summary of New keys, Strings to check and Suggestions to decide (`NotificationSettingsService.applyNewAccountSettings`). On prod (December 2026) this was 3,223 people, and the select took 3.2 s.
- **Example:** Anna in Prague gets her summary at 8:00 Prague time. A colleague in New York gets it at 8:00 New York time.

### 46. The summary includes what the person turned on

- **Decision:** The four summary emails (New keys, Strings to check, Suggestions to decide, Comments) are off by default. A new account and "Reset to Defaults" turn on New keys, Strings to check and Suggestions to decide (decision 45); Comments stays off. Their global switch is the frequency:
  - Once a frequency is set, the person turns an email on globally, and it covers every project unless a project turns it off. A project can also turn an email on when the global row is off.
  - While the frequency is Never, these switches are disabled with a tooltip, in the global table and in the project dialog, and the API refuses to turn them on (`summary_email_is_off`).
  - Choosing Never saves the four switches off and removes the project overrides that turn them on. Picking a frequency later does not turn them back on.
  - Managers get no special default. **Team decision.**
- **Why:** The same rule for everybody is easy to understand, and the user always starts in the global settings. A person can still get the summary for one project only. A switch that is on while nothing is sent would mislead, so the person decides again what to receive.
- **Example:** Eva picks "Every Monday"; all four Email switches stay off. In the Docs dialog she turns on Email for Strings to check. Her Monday summary has Docs only. She picks Never: all four switches go off, and the Docs override is removed.

### 47. Summary counters exist only for included projects

- **Decision:** A counter is written only for a (person, project) pair that the summary includes now. The email chunk deletes counters of projects that are no longer included. Turning the summary off deletes the person's counters.
- **Why:** An old `since` must not block cleanup, and a project added later must not start with a huge first summary.
- **Example:** Tom turns on Email for New keys in Docs on Friday. His summary counts Docs from Friday, not from the day the project was created.

### 48. The reset subtracts what was sent

- **Decision:** After sending, the job subtracts the sent numbers and reasons, never below 0, and sets `since` to the read time R.
- **Why:** A count can commit while the email is being built. Setting the number to 0 would lose it.
- **Example:** At 08:00:01 the job reads "5 new keys" for Anna. At 08:00:02 a run adds 2. After sending, the counter is 2, not 0, and they go into the next summary.

### 49. `next_summary_at` on `user_account`; old times are only recalculated

- **Decision:** `summary_frequency` and `next_summary_at` live on `user_account`. An empty `next_summary_at` means "not calculated yet". The scheduled check touches only people with a counter above 0. A time that is empty or more than 1 hour in the past is only recalculated, and nothing is sent. A comment counted after an empty past slot also waits for the next slot.
- **Why:** No migration and no account creation path has to set it. A person who had nothing for weeks gets the summary at their next time, not at a random minute.
- **Example:** Eva had no work for a month. A change arrives at 14:37. Her summary comes at 8:00 the next day, not at 14:38.

### 50. Time zone in `user_preferences`, default UTC

- **Decision:** `user_preferences.time_zone` sits next to the UI language and is written through `UserPreferencesController`. The browser sets it on the first visit, only when it is empty, and not while an administrator acts as the user. It is edited on `/account/profile`. The settings show it next to the frequency, with a "Set timezone ↗" link.
- **Why:** It is a personal preference like the language, with an existing controller and page. With no value, UTC still works.
- **Example:** A new user in Tokyo opens the app once. Their time zone becomes `Asia/Tokyo`, and their summary moves to 8:00 Tokyo time.

### 51. One email job type; one chunk is one email

- **Decision:** `NOTIFICATION_EMAIL` sends summaries and mention emails. Each chunk sends one email. A person whose username is not an email address (like the first `admin` of a self-hosted instance), or is an address with non-ASCII characters, gets no notification email.
- **Why:** If a node stops after the mail server took the email and before the commit, the retry sends it again. One email per chunk keeps that to one duplicate email per chunk that was running.
- **Example:** A pod stops while sending 300 summaries at 8:00, with 2 chunks running. At most two people get their summary twice.

## Comments

### 52. Mentions with @-autocomplete, saved as user IDs

- **Decision:** The comment text stores tokens like `@[user:123]`. There is no mention table. The UI shows the current name. People you can mention: everybody with access to the project, plus contributors of a community project. Editing a comment notifies only newly added mentions. Saving drops tokens of people who cannot be mentioned, and repeats that until none is left, because the text around a dropped token can join into a new one. Reading does not trust the stored text either: the comment, the notification, the email and the activity log show a name only for people who can be mentioned in the project now. So a token brought in by a project import, or of somebody who left the project, shows no name.
- **Why:** Two people can share a name, and names change. A thread has a few comments, so reading the tokens from the text is cheap.
- **Example:** There are two people called "Tom Novák". Anna picks the right one in the autocomplete, and only he is notified. When he changes his name, old comments show the new one.

### 53. Mentions cover your threads; Comments cover all comments in your languages

- **Decision:** A thread is all comments on one translation.
  - **Mentions** (`COMMENT_MENTION`, `COMMENT_REPLY`): a mention of you, or a reply in a thread you wrote in or were mentioned in. The comment request writes them, and needs view access to the translation's language, checked with the computed project permission of these few people.
  - **Comments** (`COMMENT_ADDED`): every new comment on a translation in your languages, with audience `WORK` (your edit and review languages after the project language choice). The work run counts them, like the other work types.
  - The author never gets anything. A thread person with Mentions on gets the mention or reply and is not counted for Comments; with Mentions off, they count like any reader of the language. `CommentMentions.threadUserIds` defines the thread for both places: the people in the comment and in the comments before it. The comment request keeps only the mentioned people who can be mentioned in the project now; the work run reads the tokens as stored, which is the same for its recipients, because everybody who gets work notifications can be mentioned.
  - Comments count only on keys of the default branch (decision 6), never wait for jobs or QA, and a comment deleted before the run is not counted. Editing a comment does not count it again.
  - **Team decision.**
- **Why:** Mentions and replies are the two problems of the pitch. Reviewers also want to know about every comment in their languages, not only in threads they joined. Counting plain comments in the run keeps the comment request cheap: under 50 parallel users the request-side counter waited on row locks (p95 7 s). The pending row is written with the comment, so no comment is lost.
- **Example:** Jana translates German. Anna comments on a German translation: Jana's "new comments" row counts 1. Anna then writes "@Vera can you check?": Vera, a viewer, gets the mention, and Jana's row counts 2. A community contributor mentioned in a public project gets the mention too.

### 54. Mentions go to the bell and email at once; plain comments are grouped

- **Decision:** A mention or reply is its own bell row, never grouped, and its email starts at once. It is on by default and is not repeated in the summary. Plain comments are grouped like work (decisions 41-44): one bell row per person and project, "N new comments", that grows until it ends, and an "N new comments" line in the summary. Both open the commented keys with the pre-filter. The Comments row of the settings has an In-app and an Email switch. Mention and reply emails have two limits per hour: one comment author causes at most 50 (`tolgee.notifications.mention-emails-per-author-per-hour`), and one person gets at most 20 (`tolgee.notifications.mention-emails-per-recipient-per-hour`). A limit of 0 sends no mention emails. Over a limit, the bell row is still written, only the email is skipped. The limits use the rate-limit cache, so they work only when `tolgee.cache.enabled` is on.
- **Why:** A mention is a direct question, and waiting until 8:00 the next day is too slow. One bell row per comment was too much noise (review); one growing row per project is not. Without the limits, anybody who can comment in a public project could send an email with their own text to every member, and send it again by editing the comment (review).
- **Example:** Tom gets Anna's question in the bell and by email within a minute. Five comments land on Docs during the day: Jana's bell shows one "5 new comments" row, and her daily summary says "5 new comments".

## Settings

### 55. Global settings come first

- **Decision:** A switch that is off globally is off in every project, and the project dialog shows it disabled ("Off in global settings"). The summary emails follow decision 46. Mute turns everything off for the project. "Reset to Global" deletes the project's row. "Reset to Defaults" deletes all of the person's rows and gives them the settings of a new account (decision 45): every Monday, with the New keys, Strings to check and Suggestions to decide emails on. The button shows only when the settings differ from these.
- **Why:** The user always starts in the global settings, and a project can only narrow them.
- **Example:** Eva turns In-app off for Suggestions to decide. No project dialog can turn it back on for her.
- **Rows by permission:** The project dialog shows only the rows the person's permission allows in that project (`availableGroups`, from `WorkRecipient.canReceive`): New keys need an edit language, Strings to check and Comments an edit or review language, Suggestions a language with both. The global page shows a work row when at least one project allows it, and hides "Work for you" when none does. A viewer sees only Tasks, Mentions and Account security.

### 56. One owner for the settings rule, in Kotlin only

- **Decision:** `NotificationSettingsService` owns the rule, and `SettingsSnapshot` holds its only copy. Task notifications build a snapshot for one person. The work count builds one for all recipients of the project (two queries), and the comment notifier one for the mentioned and replied people; both apply it in memory: muted projects, per-kind In-app and Email switches and project languages. There is no SQL copy of the rule. A table-driven test covers it: global off, project mute, project languages, override on and off, default Email per group, account security.
- **Why:** A rule in two languages drifts apart and needs a shared test to catch it. The count already holds the recipients in memory (decision 57), so applying the rule there costs nothing extra.
- **Example:** A later change makes project mute also stop comments. It changes `SettingsSnapshot.isEnabled` once, and every sender follows.

### 57. Recipients come from the existing permissions query

- **Decision:** Recipients and mentionable people come from `PROJECT_PERMISSIONS_CTE` in `UserAccountRepository`. It is extended to return each person's edit, state-edit (review) and view languages, each list without duplicates.
- **Why:** It already combines project permissions, organization base permissions, owners and language limits, so the count follows the same rules as the rest of Tolgee.
- **Example:** An organization member with base "translate" permission and no project row still gets new German keys, because the query includes organization base permissions.

## Database

### 58. Faster autovacuum on the three busy tables

- **Decision:** `notification_pending_revision`, `notification_pending_item` and `notification_item` get `autovacuum_vacuum_scale_factor = 0.05` and `autovacuum_vacuum_threshold = 1000` in their migrations. The default throttling stays. `fillfactor` stays at the default 100 until we measure. No `UNLOGGED` tables, no time partitions, no `TRUNCATE`.
- **Why:** These tables are written and deleted all the time. A delete leaves a dead row and its index entries until vacuum removes them. By default autovacuum starts only when 20% of a table is dead, so the due-items and sweeper scans would walk over many dead entries. Autovacuum checks a database at most once a minute, so a small table is vacuumed at most once a minute, in milliseconds. The threshold grows with the table, so a big backlog is not vacuumed every minute. `UNLOGGED` tables are emptied after a crash, so pending changes would be lost (decision 27). A time partition would need the time column in the upsert's PK.
- **Example:** Usually `notification_pending_item` holds a few hundred rows and is vacuumed after about 1,000 dead rows. After a 1M-key import it holds 1M rows and is vacuumed after about 51k dead rows, not after 200k as by default.

### 59. `notification_pending_item.id` is an identity column, not `SequenceIdProvider`

- **Decision:** The ID comes from a Postgres identity column (`autoIncrement` in Liquibase). The table has no JPA entity.
- **Why:** Expansion inserts the items of a whole page with one `insert … select`, so Kotlin cannot give each row an ID first. `nextval('hibernate_sequence')` in that insert would use up 1000 IDs for each row, because that sequence steps by 1000 and Hibernate gives out the IDs in between. No other table points to these IDs.
- **Example:** A page of 500 changed translations makes 500 items in one statement. With the shared sequence, it would use 500,000 IDs. With the identity column, it uses 500.

### 60. A base text change makes the key's other translations items

- **Decision:** When a revision changes the text of a base translation, expansion also makes "strings to check" items for the key's other non-empty translations. Activity logging does not change.
- **Why:** An import marks those translations outdated with one bulk update (`TranslationService.setOutdatedBatch`), and a bulk update writes no activity. Without this rule, the outdated translations of an import would never be checked. When the outdated flags are logged too, as in the editor, the same item comes twice, and counting merges the two (decision 12).
- **Example:** Marek imports a new English text for `cart.total`. The German and French translations become outdated, and Tom and Eva get "2 strings to check".

### 61. One-click unsubscribe from the summary email

- **Decision:** Each summary email has the `List-Unsubscribe` and `List-Unsubscribe-Post: List-Unsubscribe=One-Click` headers (RFC 8058). The link is `/api/public/notifications/summary-unsubscribe?token=…` on `tolgee.back-end-url`, or on the front-end URL when that is not set.
  - The token is a ticket of type `SUMMARY_UNSUBSCRIBE` (`SummaryUnsubscribeService.createToken`). Each email gets a new one, valid for 30 days. It can't sign anyone in or open anything else. It stops working when the account's sign-in tokens are invalidated: a password change or reset, turning MFA on or off, or a change of the sign-in method. Then the person uses the notification settings.
  - A POST sets the frequency to Never with `NotificationSettingsService.changeSummaryFrequency`, like the settings page, so the work email switches go off too (decision 46). It sends the event only when the frequency changes, so a second unsubscribe reports nothing. Mail clients POST a form or no body; this POST has no endpoint rate limit, only the global per-IP limit of every request that is not signed in, because it comes from the shared servers of Gmail or Yahoo. The page POSTs JSON with the optional reason (`SummaryUnsubscribeReason`) and `otherText` (at most 500 characters), with a per-IP rate limit.
  - A GET changes nothing. It redirects to the page `/unsubscribe/summary?token=…`, which needs no sign-in. The page asks for the reason only on Cloud (`billing.enabled`), above the button, and choosing nothing doesn't block the button.
  - The email text also has an "Unsubscribe" link under the line about why the person gets the email. It uses the same token and opens the page directly.
- **Why:** Gmail and Yahoo show their own "Unsubscribe" button for these headers, and they expect it from bulk senders, together with a visible link in the text. A person who can stop the email in one click reports it as spam less often, and spam reports hurt the sender reputation of the domain. A mail client that doesn't support one-click opens the link in a browser, so a GET must not unsubscribe: link scanners open links too. 30 days covers four weekly summaries and an inbox clean-up; an expired link in Gmail fails without telling the person.
- **Example:** Eva clicks "Unsubscribe" next to the sender name in Gmail. Gmail POSTs to the link, her summary becomes Never, and PostHog gets `NOTIFICATION_SUMMARY_FREQUENCY_CHANGE` with `from` WEEKLY, `to` OFF and `setBy` UNSUBSCRIBE_LINK. Tom's mail client opens the link in a browser instead: he picks "I get too many emails" and clicks the button, and the event also has `reason` TOO_MANY_EMAILS.
