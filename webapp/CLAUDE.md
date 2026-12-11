# Webapp Translation Guidelines

## Adding New Translation Keys via API

When adding new translation keys, use the Tolgee REST API at `https://app.tolgee.io`. The API key is stored in
`.env.development.local` as `VITE_APP_TOLGEE_API_KEY`.

**Important:** Do NOT edit local translation files (`src/i18n/en.json`, etc. — the `pull.path` in
`.tolgeerc.json`). Tolgee serves translations at runtime
via its API/CDN, so local files are only fallbacks shipped with the repo. New keys only need to be created via the
Tolgee REST API — the running app will pick them up automatically.

**Important:** Before making any Tolgee API call that changes data, present a summary of ALL planned actions upfront
(glossary terms, key import, descriptions, tagging, context upload, machine translation) with the full details (key
names, translations, descriptions, glossary terms, tags, etc.). Ask the user for confirmation once, then execute all
calls together.

**Important:** Always upload screenshots and set a description for each key. Upload BigMeta context when at least 2
related keys are present.

**Important:** Always provide `defaultValue` when using the `T` component or `t()` function. This ensures the UI
displays meaningful text before translations are uploaded to Tolgee, which is needed for screenshots to show correct
initial values.

**Important:** Never concatenate translated text with other strings. Instead, use ICU message format parameters.

```tsx
// T component
<T keyName="my_key" defaultValue="My default text" />

// T component with params
<T keyName="my_key" defaultValue="Hello {name}" params={{ name: userName }} />

// t() function
t('my_key', 'My default text')

// t() function with params
t('my_key', 'Hello {name}', { name: userName })

// WRONG — don't concatenate:
// {t('greeting')} — {name}

// CORRECT — use params:
// {t('greeting', 'Hello — {name}', { name })}
```

### 1. Find Glossary Terms

Do this before you present the summary. The glossary must be ready before the keys are created, because new keys
are machine translated right away.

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

For each new term, propose:

- the English term (the API rejects terms longer than 50 characters)
- a short description of what it means in Tolgee
- flags: `flagNonTranslatable`, `flagCaseSensitive`, `flagAbbreviation`, `flagForbiddenTerm`
- a translation for each project language (`GET /v2/projects/languages`), unless the term is non-translatable

Put the terms in the summary. In the same question, ask the user how to add them:

1. The user adds `TOLGEE_PAT=tgpat_...` to `.env.development.local`. Claude then adds the terms via the API.
2. The user has no PAT. The user adds the terms in the Tolgee UI.

### 2. Take Screenshot and Get Key Positions

Before creating keys, take a screenshot of the running app so the screenshot shows the UI with `defaultValue` text.
Use Playwright MCP to navigate to the page, take a screenshot, and call `window.__tolgee.getVisibleKeys()` to get
all visible translation keys with their positions.

**Important:** Resize the Playwright viewport to a fixed size (e.g. 1280x720) **before** navigating to the page.
The positions from `getVisibleKeys()` are in CSS pixels relative to the viewport, so the viewport dimensions must
match the screenshot dimensions. Without this, highlights will be offset in Tolgee.

```js
// Set a fixed viewport size first
await page.setViewportSize({ width: 1280, height: 720 });

// Navigate and get visible keys with positions
const keys = await page.evaluate(() => window.__tolgee.getVisibleKeys());
// Returns: [{ keyName, keyNamespace, position: { x, y, width, height } }, ...]

// Take screenshot
await page.screenshot({ path: 'screenshot.png' });
```

### 3. Upload the Image

**Endpoint:** `POST https://app.tolgee.io/v2/image-upload`

```bash
curl -X POST "https://app.tolgee.io/v2/image-upload" \
  -H "X-API-Key: ${VITE_APP_TOLGEE_API_KEY}" \
  -F "image=@screenshot.png"
```

Response includes `"id": 123456` — this is the `uploadedImageId` for the key import.

### 4. Add Glossary Terms

Skip this step when step 1 found no new terms.

**With a PAT.** Only a PAT (Personal Access Token) can change glossary terms. The project API key is rejected. The
PAT owner needs the Maintainer role in the organization.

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

**Without a PAT.** Show the terms as a table (term, description, flags, translations). Ask the user to add them in
the Tolgee UI and to tell you when it is done. Then call `glossary-highlights` again and check that every term is
found. Do not create the keys before that.

### 5. Import the Keys

Use `single-step-import-resolvable` to create all keys at once with their translations and screenshot
references in a single API call.

**Endpoint:** `POST https://app.tolgee.io/v2/projects/single-step-import-resolvable`

```bash
curl -X POST "https://app.tolgee.io/v2/projects/single-step-import-resolvable" \
  -H "X-API-Key: ${VITE_APP_TOLGEE_API_KEY}" \
  -H "Content-Type: application/json" \
  -d '{
    "keys": [
      {
        "name": "my_key",
        "translations": {
          "en": {
            "text": "English text",
            "resolution": "EXPECT_NO_CONFLICT"
          }
        },
        "screenshots": [{
          "uploadedImageId": 123456,
          "positions": [{"x": 100, "y": 200, "width": 150, "height": 40}]
        }]
      }
    ]
  }'
```

`uploadedImageId` is the `id` returned in step 3. It links the screenshot to the key. Use the same id for every key
visible on that screenshot.

Map each entry from `getVisibleKeys()` to a key in the `keys` array, using the `position` values for `positions`.
A key appearing multiple times (e.g. repeated buttons) should have multiple entries in `positions`.
Only provide translations for the base language (English [en]).

The request accepts `name`, `namespace`, `translations` and `screenshots`.

`resolution` is `OVERRIDE` by default, which overwrites an existing translation. Use
`EXPECT_NO_CONFLICT` when the keys are meant to be new — a conflicting translation then fails the
whole request with `400 expect_no_conflict_failed` and writes nothing, and the conflicting keys
are listed in the error's `params`.

### 6. Set Key Descriptions

The AI translator reads the description, so a good one gives better translations. The import cannot set it. Look up
the key IDs, then set the description of each key. Keep the IDs for step 9.

```bash
# Response: _embedded.keys[] with id, name and namespace
curl -s -X POST "https://app.tolgee.io/v2/projects/keys/info" \
  -H "X-API-Key: ${VITE_APP_TOLGEE_API_KEY}" \
  -H "Content-Type: application/json" \
  -d '{
    "keys": [
      { "name": "my_translation_key_1" },
      { "name": "my_translation_key_2", "namespace": "my-namespace" }
    ],
    "languageTags": ["en"]
  }'

curl -X PUT "https://app.tolgee.io/v2/projects/keys/${KEY_ID}" \
  -H "X-API-Key: ${VITE_APP_TOLGEE_API_KEY}" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "my_translation_key_2",
    "namespace": "my-namespace",
    "description": "Button in the AI review panel. Starts an AI check of the selected translations."
  }'
```

This endpoint also renames and moves keys: always send the key's own `name` and `namespace`.

How to write a description:

- Keep it short: usually one sentence. Use more only when placeholders need explaining.
- Say where the text appears (button, dialog title, tooltip, error) and what it does or means.
- Explain each placeholder, e.g. `{count} is the number of selected keys`.
- Do not repeat the text itself.

### 7. Tag Keys as Draft

Tag keys with the current branch name (without username prefix). Format: `draft: <feature-name>`

**Endpoint:** `PUT https://app.tolgee.io/v2/projects/tag-complex`

```bash
curl -X PUT "https://app.tolgee.io/v2/projects/tag-complex" \
  -H "X-API-Key: ${VITE_APP_TOLGEE_API_KEY}" \
  -H "Content-Type: application/json" \
  -d '{
    "filterKeys": [
      { "name": "my_translation_key_1" },
      { "name": "my_translation_key_2", "namespace": "my-namespace" }
    ],
    "tagFiltered": ["draft: my-feature-branch"]
  }'
```

Each `filterKeys` entry matches on name **and** namespace, so pass the `namespace` of every
namespaced key (the `keyNamespace` from `getVisibleKeys()`). Omitting it means the default
namespace, and a namespaced key silently stays untagged while the call still returns 200.

Verify the tags landed rather than trusting the status code — query the keys back with
`filterTag` and check the count matches:

```bash
curl -s -G "https://app.tolgee.io/v2/projects/translations" \
  -H "X-API-Key: ${VITE_APP_TOLGEE_API_KEY}" \
  --data-urlencode "languages=en" \
  --data-urlencode "filterTag=draft: my-feature-branch"
```

### 8. Upload Context (Related Keys)

Store which keys appear together on the same page/component for better MT suggestions. Requires at least 2 keys.

**Endpoint:** `POST https://app.tolgee.io/v2/projects/big-meta`

```bash
curl -X POST "https://app.tolgee.io/v2/projects/big-meta" \
  -H "X-API-Key: ${VITE_APP_TOLGEE_API_KEY}" \
  -H "Content-Type: application/json" \
  -d '{
    "relatedKeysInOrder": [
      { "keyName": "key_appearing_on_same_page_1" },
      { "keyName": "key_appearing_on_same_page_2" },
      { "keyName": "key_appearing_on_same_page_3" }
    ]
  }'
```

### 9. Machine Translate the Keys

Start one batch machine translation for the new keys (IDs from step 6) into every language except the base one.

```bash
# Target languages: _embedded.languages[] where base is false
curl -s "https://app.tolgee.io/v2/projects/1/languages?size=100" -H "X-API-Key: ${VITE_APP_TOLGEE_API_KEY}"

# The response has the batch job id
curl -X POST "https://app.tolgee.io/v2/projects/1/start-batch-job/machine-translate" \
  -H "X-API-Key: ${VITE_APP_TOLGEE_API_KEY}" \
  -H "Content-Type: application/json" \
  -d '{"keyIds": [111, 222], "targetLanguageIds": [2, 6]}'
```

Wait until the job has finished. Check its `status` about every 10 seconds:

```bash
curl -s "https://app.tolgee.io/v2/projects/1/batch-jobs/${JOB_ID}" -H "X-API-Key: ${VITE_APP_TOLGEE_API_KEY}"
```

`PENDING` and `RUNNING` mean the job is still going. The work is done only when the status is `SUCCESS`. On
`FAILED` or `CANCELLED`, show the user the `errorMessage`.

## Branch Tagging Convention

- Extract feature name from branch: `username/feature-name` → `feature-name`
- Tag format: `draft: <feature-name>`
- Example: Branch `jancizmar/batch-job-optimization` → Tag `draft: batch-job-optimization`
