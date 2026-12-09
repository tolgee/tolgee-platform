import * as untitled from '../../src/icons';
import * as custom from '../../src/icons/custom';

export type IconMeaning = {
  means: string;
};

export type IconSource = 'untitled' | 'custom';

type IconComponent = (props: {
  width?: number;
  height?: number;
}) => JSX.Element;

const byName = (a: string, b: string) =>
  a.localeCompare(b, 'en', { numeric: true, sensitivity: 'base' });

export const iconEntries = (source: IconSource) =>
  Object.entries(
    (source === 'untitled' ? untitled : custom) as Record<
      string,
      IconComponent
    >,
  ).sort(([a], [b]) => byName(a, b));

export const meaningOf = (source: IconSource, name: string) =>
  (ICON_MEANINGS[source] as Record<string, IconMeaning | undefined>)[name];

export const anchorOf = (source: IconSource, name: string) =>
  `icon-${source}-${name.toLowerCase()}`;

export const ICON_MEANINGS: {
  untitled: Partial<Record<keyof typeof untitled, IconMeaning>>;
  custom: Partial<Record<keyof typeof custom, IconMeaning>>;
} = {
  untitled: {
    AlignLeft: {
      means: 'Word-based usage — marks a plan metric counted in hosted words.',
    },
    Bold01: { means: 'Bold, in the HTML template editor toolbar.' },
    ClockRefresh: {
      means: 'Reset to the current time, in the billing test clock.',
    },
    Cloud01: { means: 'Tolgee Cloud — marks a cloud subscription.' },
    Download02: { means: 'Download a usage report.' },
    Flag01: { means: 'Features granted to a subscription.' },
    Italic01: { means: 'Italic, in the HTML template editor toolbar.' },
    Lock01: {
      means: 'Locked — plan tiers that follow a template and cannot be edited.',
    },
    PieChart01: { means: 'Usage breakdown of a plan or invoice.' },
    Server01: { means: 'Self-hosted — marks a self-hosted subscription.' },
    Share04: {
      means: 'Opens in a new place — the full feature list of a plan.',
    },
    Sliders01: { means: 'Default word tiers, in plan administration.' },
    Underline01: { means: 'Underline, in the HTML template editor toolbar.' },
    XClose: {
      means: 'Close — dismisses a dialog, panel or banner, removes a chip.',
    },
    X: { means: 'Close, lighter weight.' },
    Plus: {
      means: 'Add — the primary create action on lists and detail screens.',
    },
    PlusCircle: {
      means:
        'Add, emphasized — empty states and stat blocks where a plain Plus would be lost.',
    },
    MinusCircle: {
      means: 'Remove — the counterpart of PlusCircle in merges and stats.',
    },
    Trash01: { means: 'Delete permanently.' },
    Edit02: { means: 'Edit — switches an item into edit mode.' },
    Edit01: { means: 'Edit, alternative weight.' },
    Edit05: { means: 'Contribute a translation, from the community banner.' },
    Copy06: { means: 'Copy to clipboard.' },
    RefreshCcw01: { means: 'Refresh — reloads the data on screen.' },
    RefreshCw01: { means: 'Retry — runs a failed AI review again.' },
    RefreshCcw02: { means: 'Recalculate statistics.' },
    ReverseLeft: { means: 'Revert a suggestion back to the previous value.' },
    PlayCircle: { means: 'Run a batch operation.' },
    Send03: { means: 'Send a comment.' },
    Share03: { means: 'Share an activity item.' },
    CameraPlus: { means: 'Attach a screenshot to a key.' },
    ChevronDown: { means: 'Expand a collapsed section.' },
    ChevronUp: { means: 'Collapse an expanded section.' },
    ChevronRight: {
      means: 'Forward — pagination, scrolling, drilling into a detail.',
    },
    ChevronLeft: { means: 'Back.' },
    DotsVertical: { means: 'Row menu — the context menu of a single item.' },
    DotsHorizontal: { means: 'More — collapsed QA badges.' },
    DotsGrid: { means: 'Drag handle for reordering.' },
    HomeLine: { means: 'Home — my tasks, project dashboard.' },
    LayoutGrid02: { means: 'Grid view of translations.' },
    LayoutLeft: { means: 'List view of translations.' },
    LayoutAlt04: { means: 'Project overview.' },
    Rows03: { means: 'Task list as rows.' },
    SearchSm: { means: 'Search — marks a search input.' },
    FilterLines: { means: 'Filter.' },
    Folder: { means: 'A project used as a source to copy from.' },
    Check: {
      means: 'Done — a resolved comment, a passed check, a completed step.',
    },
    CheckCircle: {
      means: 'Success — a finished operation or a satisfied condition.',
    },
    CheckCircleBroken: { means: 'Partially done.' },
    CheckDone01: {
      means:
        'Settled — an import conflict or suggestion that has been resolved.',
    },
    XCircle: { means: 'Remove a file that was dropped in.' },
    PauseCircle: {
      means: 'Disable a user — suspends their access without removing them.',
    },
    Hourglass03: { means: 'Waiting — items queued and not processed yet.' },
    AlertTriangle: { means: 'Warning — needs attention but is not a failure.' },
    AlertCircle: { means: 'Error — a failed webhook or import row.' },
    InfoCircle: { means: 'Neutral explanation of a setting or a price.' },
    HelpCircle: { means: 'Hint — opens help next to a field or setting.' },
    Lightbulb02: { means: 'Example — a preview dataset.' },
    Flag02: { means: 'Translation state marker.' },
    Zap: { means: 'Machine translated — marks an auto-filled key cell.' },
    Stars01: { means: 'AI review — its score badge and the rules it applied.' },
    Translate01: { means: 'Translating as an activity, not a language.' },
    Globe01: { means: 'The languages of a project.' },
    Globe02: { means: 'Language switch in the translation controls.' },
    BookClosed: { means: 'Glossary.' },
    BookOpen01: { means: 'Documentation.' },
    ClipboardCheck: {
      means: 'Task — a unit of work assigned to a translator or reviewer.',
    },
    AlarmClock: { means: 'Task due date.' },
    BarChartSquare01: { means: 'Task statistics.' },
    Calendar: { means: 'Date picker.' },
    ClockRewind: { means: 'History — the activity log.' },
    ClockStopwatch: { means: 'Trial countdown.' },
    ShoppingCart01: { means: 'Ordering — paid translations and paid seats.' },
    MessageTextSquare02: { means: 'Comment or discussion on a key.' },
    MessageSquare01: { means: 'Chat support.' },
    Users01: { means: 'Community translators.' },
    CursorClick02: {
      means: 'Contribute — the community sidebar call to action.',
    },
    Star01: { means: 'A language the user contributes to, in the community.' },
    User01: { means: 'A single user or member.' },
    Bell01: { means: 'Notifications.' },
    Mail01: { means: 'E-mail — contact and invitations.' },
    Link02: { means: 'Invitation link.' },
    Link01: { means: 'Copy the link to a public profile.' },
    ArrowNarrowRight: { means: 'Source term to target term in the glossary.' },
    ArrowUpRight: { means: 'External link — leaves Tolgee.' },
    LinkExternal01: { means: 'External link.' },
    LinkExternal02: { means: 'External link.' },
    SwitchHorizontal01: {
      means: 'A connection between Tolgee and another system.',
    },
    File02: { means: 'A selected or droppable file.' },
    UploadCloud02: { means: 'Import — brings data in from a file.' },
    UploadCloud01: {
      means: 'Drop area for an upload.',
    },
    FileDownload03: { means: 'Export — takes data out to a file.' },
    Code01: { means: 'Integration snippet in a guide.' },
    Code02: {
      means: 'Generated code — an AI result or the project code view.',
    },
    Terminal: { means: 'CLI guide.' },
    GitBranch02: { means: 'A branch.' },
    GitMerge: { means: 'Merging a branch.' },
    ShieldTick: { means: 'A protected branch.' },
    Key02: { means: 'Credentials — password and SSO sign-in.' },
    Key01: { means: 'A passkey.' },
    Fingerprint01: { means: 'Sign in with a passkey.' },
    ShieldOff: { means: 'Two-factor authentication is off.' },
    LogIn01: { means: 'Sign in through a third party.' },
    Eye: { means: 'Reveal the password.' },
    EyeOff: { means: 'Hide the password.' },
    Settings01: { means: 'Settings of the thing at hand.' },
    Moon01: { means: 'Dark theme.' },
    Sun: { means: 'Light theme.' },
    ArrowUp: {
      means: 'The up arrow key, drawn inside a keyboard shortcut hint.',
    },
    ArrowDown: {
      means: 'The down arrow key, drawn inside a keyboard shortcut hint.',
    },
    ArrowLeft: {
      means: 'The left arrow key, drawn inside a keyboard shortcut hint.',
    },
    ArrowRight: {
      means: 'The right arrow key, drawn inside a keyboard shortcut hint.',
    },
    CornerDownLeft: {
      means: 'The Enter key, drawn inside a keyboard shortcut hint.',
    },
    Keyboard02: { means: 'Keyboard shortcuts.' },
  },

  custom: {
    AzureDevOps: { means: 'Azure DevOps, as a Git provider.' },
    Bitbucket: { means: 'Bitbucket, as a Git provider.' },
    GitHub: {
      means: 'GitHub, on sign-in, in the help menu and as a Git provider.',
    },
    GitLab: { means: 'GitLab, as a Git provider.' },
    Google: { means: 'Google, on sign-in.' },
    Slack: { means: 'The Slack integration.' },
    Mt: { means: 'Machine translation, as a source of a translation.' },
    MachineTranslation: { means: 'Not used in the app at the moment.' },
    TranslationMemory: { means: 'Translation memory as a source.' },
    TranslationMemoryAlt: { means: 'Not used in the app at the moment.' },
    BackTranslation: { means: 'Not used in the app at the moment.' },
    Suggestion: { means: 'Not used in the app at the moment.' },
    SuggestionsToDecide: { means: 'Suggestions that wait for a decision.' },
    OtherLanguages: { means: 'Not used in the app at the moment.' },
    Translation: { means: 'Not used in the app at the moment.' },
    QaCheck: { means: 'A quality-assurance check.' },
    CheckCircleDash: { means: 'A check that has not run yet.' },
    QsFinished: { means: 'The quick start guide, finished.' },
    Taskinfo: { means: 'Not used in the app at the moment.' },
    TaskDetail: { means: 'Not used in the app at the moment.' },
    Projects: { means: 'Not used in the app at the moment.' },
    Integration: { means: 'An integration with another tool.' },
    Dropzone: { means: 'Not used in the app at the moment.' },
    Preview: { means: 'Not used in the app at the moment.' },
    Stars: { means: 'AI — marks a generated suggestion.' },
    CopyBase: { means: 'Copy the base language value into a translation.' },
    Tada: { means: 'Celebration after finishing a flow.' },
    Celebration: { means: 'Not used in the app at the moment.' },
    Rocket: { means: 'Not used in the app at the moment.' },
    RocketFilled: { means: 'Launch or upgrade, filled.' },
    CameraSad: { means: 'Not used in the app at the moment.' },
    ArrowRight: {
      means: 'Right arrow.',
    },
    ArrowDropDown: { means: 'Dropdown caret.' },
    Branch: { means: 'A branch.' },
    CheckDone: { means: 'Completed.' },
    Settings: { means: 'Not used in the app at the moment.' },
    Sort: { means: 'Sorting of a list.' },
    FilterLines2: { means: 'Not used in the app at the moment.' },
    Import: { means: 'Not used in the app at the moment.' },
    Export: { means: 'Not used in the app at the moment.' },
    UserAdd: { means: 'Not used in the app at the moment.' },
    UserSetting: { means: 'Not used in the app at the moment.' },
    CheckBoxOutlineBlank: {
      means: 'An empty checkbox.',
    },
    TwoLinesVertical: { means: 'Not used in the app at the moment.' },
  },
};
