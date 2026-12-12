# Webapp Translation Guidelines

## Adding New Translation Keys

New keys are created with the Tolgee MCP server (tools named `mcp__tolgee__*`) in the Tolgee project of the webapp:
project `1` at `https://app.tolgee.io` (`projectId` in `.tolgeerc.json`).

The point of the workflow: **one `create_keys` call carries everything Tolgee knows about a key**: English text,
description, usage context, screenshot with positions, tags and related keys. Tolgee translates new keys right
after they are created and does not translate them again when context arrives later. A key created bare and
enriched afterwards is translated badly.

**Important:** Do NOT edit local translation files (`src/i18n/en.json`, etc.: the `pull.path` in
`.tolgeerc.json`). Tolgee serves translations at runtime via its API/CDN, so local files are only fallbacks shipped
with the repo.

**Important:** Always provide `defaultValue` when using the `T` component or `t()` function. The UI then shows
meaningful text before the keys exist in Tolgee, which the screenshots need.

**Important:** Never concatenate translated text with other strings. Use ICU message format parameters.

```tsx
// T component
<T keyName="my_key" defaultValue="My default text" />

// T component with params
<T keyName="my_key" defaultValue="Hello {name}" params={{ name: userName }} />

// t() function
t('my_key', 'My default text')

// t() function with params
t('my_key', 'Hello {name}', { name: userName })

// WRONG: don't concatenate
// {t('greeting')}: {name}

// CORRECT: use params
// {t('greeting', 'Hello: {name}', { name })}
```

### Connecting the MCP server

```bash
claude mcp add --transport http tolgee https://app.tolgee.io/mcp/developer
```

Then run `/mcp` and sign in (OAuth, no API key needed). Pass `projectId: 1` to every tool.

When `create_keys` lacks the `usageContext` and `screenshots` fields, or `get_image_upload_url` is missing, the
connection predates the current server and needs a reconnect in `/mcp`.

### 1. Find Glossary Terms

The glossary must be ready before the keys are created, because new keys are translated right away.

The MCP server has no glossary tools yet, so this step uses the REST API. The project API key is in
`.env.development.local` as `VITE_APP_TOLGEE_API_KEY`.

Read the English texts of the new keys and find terms a translator could get wrong: feature names (e.g.
"AI review"), words with a fixed meaning in Tolgee, and words that must stay in English.

Find the project's glossary and skip the terms it already has:

```bash
# Organization ID is organizationOwner.id
curl -s "https://app.tolgee.io/v2/projects/1" -H "X-API-Key: ${VITE_APP_TOLGEE_API_KEY}"

# Glossaries assigned to the project: _embedded.glossaries[].id
curl -s "https://app.tolgee.io/v2/projects/1/glossaries" -H "X-API-Key: ${VITE_APP_TOLGEE_API_KEY}"

# Existing glossary terms found in a text: _embedded.glossaryHighlights[].value.
# Call it for the English text of each new key.
curl -s -X POST "https://app.tolgee.io/v2/projects/1/glossary-highlights" \
  -H "X-API-Key: ${VITE_APP_TOLGEE_API_KEY}" \
  -H "Content-Type: application/json" \
  -d '{"text": "Run AI review on the selected translations", "languageTag": "en"}'
```

A new term has:

- the English term (the API rejects terms longer than 50 characters)
- a short description of what it means in Tolgee
- flags: `flagNonTranslatable`, `flagCaseSensitive`, `flagAbbreviation`, `flagForbiddenTerm`
- a translation for each project language (`list_languages`), unless the term is non-translatable

### 2. Take Screenshots and Get Key Positions

Take a screenshot of each screen or state that shows new keys, in the running app, before the keys exist. Use
Playwright MCP to navigate to the page, take the screenshot, and call `window.__tolgee.getVisibleKeys()` to get
the visible keys with their positions.

**Important:** Positions are in pixels of the uploaded image. `getVisibleKeys()` returns CSS pixels relative to
the viewport, so the image must be exactly the viewport, one image pixel per CSS pixel. Set a fixed viewport
size **before** navigating, do not use `fullPage`, and take the screenshot with `scale: 'css'` (a high-DPI
screen otherwise gives an image twice the size and the highlights land in the wrong place).

```js
await page.setViewportSize({ width: 1280, height: 720 });

// after navigating to the page:
const keys = await page.evaluate(() => window.__tolgee.getVisibleKeys());
// Returns: [{ keyName, keyNamespace, position: { x, y, width, height } }, ...]

await page.screenshot({ path: 'screenshot.png', scale: 'css' });
```

Every new key must lie fully inside the screenshot: `x >= 0`, `y >= 0`, `x + width <= 1280` and
`y + height <= 720`. A key that is outside it, cut off at an edge, or missing from `getVisibleKeys()` (e.g.
below the fold or in a scrolled list) gets a wrong or no highlight. Scroll it into view, call `getVisibleKeys()`
again (positions change with scrolling) and take the screenshot after that:

```js
await page.evaluate((y) => window.scrollBy(0, y - 100), key.position.y);
```

Keys in a scrollable container scroll with that container (`element.scrollIntoView({ block: 'center' })`), not
with the window. When the new keys do not fit into one viewport, take one screenshot per scroll position, each
with the positions read at that position.

### 3. Add Glossary Terms

Skip this step when step 1 found no new terms.

Only a PAT (Personal Access Token) can change glossary terms: the project API key is rejected. The PAT is
`TOLGEE_PAT` in `.env.development.local`, and its owner needs the Maintainer role in the organization. Without a
PAT, terms are added in the Tolgee UI; `glossary-highlights` shows when they are in place.

```bash
# Create the term with its English text. The response has term.id
curl -X POST "https://app.tolgee.io/v2/organizations/${ORGANIZATION_ID}/glossaries/${GLOSSARY_ID}/terms" \
  -H "X-API-Key: ${TOLGEE_PAT}" \
  -H "Content-Type: application/json" \
  -d '{
    "text": "AI review",
    "description": "Tolgee feature where AI checks translations and gives them a score",
    "flagNonTranslatable": false,
    "flagCaseSensitive": false,
    "flagAbbreviation": false,
    "flagForbiddenTerm": false
  }'

# Add the translation, once for each language
curl -X POST "https://app.tolgee.io/v2/organizations/${ORGANIZATION_ID}/glossaries/${GLOSSARY_ID}/terms/${TERM_ID}/translations" \
  -H "X-API-Key: ${TOLGEE_PAT}" \
  -H "Content-Type: application/json" \
  -d '{"languageTag": "cs", "text": "..."}'
```

### 4. Upload the Screenshots

For each screenshot, call `get_image_upload_url` and upload the file to the returned `uploadUrl`. The URL needs
no credentials:

```bash
curl -F image=@screenshot.png "<uploadUrl>"
# Response: {"uploadedImageId": 123456}
```

Do this right before step 5: the URL expires in a few minutes (`expiresInSeconds`). Do not use `upload_image`,
which sends the image bytes through the model.

### 5. Create the Keys

Create all the keys in **one** `create_keys` call:

```json
{
  "projectId": 1,
  "keys": [
    {
      "name": "ai_review_run_button",
      "translations": { "en": "Run AI review" },
      "description": "Button that starts an AI check of the selected translations.",
      "usageContext": [
        {
          "component": "AiReviewPanel",
          "description": "Side panel of the translations view. Primary button at the bottom, shown when at least one translation is selected. Narrow panel, keep it short."
        }
      ],
      "tags": ["draft: my-feature-branch"],
      "screenshots": [
        {
          "uploadedImageId": 123456,
          "description": "Translations view, AI review panel open, two translations selected, 1280x720",
          "positions": [{ "x": 100, "y": 200, "width": 150, "height": 40 }]
        }
      ]
    },
    {
      "name": "ai_review_selected_count",
      "translations": { "en": "{count, plural, one {# translation selected} other {# translations selected}}" },
      "description": "Label above the run button. {count} is the number of selected translations.",
      "usageContext": [
        { "component": "AiReviewPanel", "description": "Summary line above the run button of the side panel." }
      ],
      "tags": ["draft: my-feature-branch"],
      "screenshots": [
        {
          "uploadedImageId": 123456,
          "description": "Translations view, AI review panel open, two translations selected, 1280x720",
          "positions": [{ "x": 100, "y": 160, "width": 220, "height": 24 }]
        }
      ]
    }
  ],
  "relatedKeysInOrder": [
    [{ "keyName": "ai_review_selected_count" }, { "keyName": "ai_review_run_button" }]
  ]
}
```

Every key gets all of these:

- **`translations`**: the base language (English, `en`) only, the same text as the `defaultValue` in the code.
- **`description`**: what the text is. See below.
- **`usageContext`**: where the text is used. See below.
- **`tags`**: `draft: <feature-name>`, see [Branch Tagging Convention](#branch-tagging-convention).
- **`screenshots`**: the `uploadedImageId` from step 4, a `description` of what the screenshot shows (page,
  component, state, viewport), and the key's `positions` from step 2. A later agent finds the screenshot to
  replace by this description, without opening the image.
- **`namespace`**: the `keyNamespace` from `getVisibleKeys()`, when the key has one.

`relatedKeysInOrder` is a list of groups: one group per screen or component, keys in the order they appear. Keys
in different groups are not related. Put every new key in a group of at least 2 keys; a group may also name keys
that already exist.

An `uploadedImageId` works in one call only. That is why all the keys of a screenshot go into the same call, each
naming the same id with its own positions.

**Check the result.** `skippedExistingKeys` lists keys that already existed. Only their screenshots were
attached: their text, description, usage context and tags were **not** changed. `update_key` (description,
usage context), `set_translation` (text) and `tag_keys` change existing keys.

#### How to write a description

- Keep it short: usually one sentence. Use more only when placeholders need explaining.
- Say what kind of text it is (button, dialog title, tooltip, error) and what it does or means.
- Explain each placeholder, e.g. `{count} is the number of selected keys`.
- Do not repeat the text itself.

#### How to write usage context

The AI translator reads it. It is the knowledge you have from reading the code and a translator does not: write
it for someone who cannot read the code.

- One entry for each component that renders the key. `component` is the component name as in the code (e.g.
  `AiReviewPanel`).
- `description` (at most 500 characters): what the component is and where it sits in the app, what the user is
  doing there, where in the component the text appears, and constraints such as tight space or a line that must
  not wrap.
- Do not repeat the key description. The description says what the text is, usage context says where it lives.
- At most 10 entries. For a key reused across many places, list the most important ones.

### 6. Check the Screenshots for Duplicates

Call `get_key_screenshots` for each new key and compare the screenshots by their description, size and
positions. A key ends up with duplicates when the same screen was attached more than once, e.g. after a repeated
run or because `create_keys` attaches screenshots also to keys it skipped. Keep one screenshot per screen and
state, and detach the rest from the key with `remove_key_screenshots`.

### Changing the UI of existing keys

When a change makes a screenshot or usage context outdated (a redesign, a text moved to another component):

- Usage context: `update_key` with the full new `usageContext` list. It replaces the old list.
- Screenshot: find the old one with `list_screenshots` or `get_key_screenshots` by its description. Upload the
  new image (step 4) and attach it with `add_key_screenshots` to every key of the old one, then delete the old
  one with `delete_screenshots`. When `keyCount` is higher than the number of keys listed, get all the keys with
  `list_keys` and `filterScreenshotId`, so no key loses its screenshot.

## Branch Tagging Convention

- Extract feature name from branch: `username/feature-name` → `feature-name`
- Tag format: `draft: <feature-name>`
- Example: Branch `jancizmar/batch-job-optimization` → Tag `draft: batch-job-optimization`
