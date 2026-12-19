import { act } from 'react';
import { createRoot, Root } from 'react-dom/client';

import { SourceChangeSettings } from 'tg.ee.module/aiReview/settings/SourceChangeSettings';

const translations: Record<string, string> = {
  source_change_human_edited_label: 'Upraveno člověkem',
  source_change_human_edited_hint:
    'Napsáno nebo změněno člověkem, zatím nezkontrolováno.',
  source_change_human_reviewed_label: 'Zkontrolováno člověkem',
  source_change_human_reviewed_hint: 'Označeno jako zkontrolované osobou.',
  source_change_action_retranslate: 'Přeložit znovu',
  source_change_action_mark_outdated: 'Označit jako zastaralé',
};

vi.mock('@tolgee/react', () => ({
  useTranslate: () => ({
    t: (key: string) => translations[key] ?? key,
  }),
}));

vi.mock('tg.hooks/useProject', () => ({
  useProject: () => ({ id: 1 }),
}));

vi.mock('tg.hooks/useProjectPermissions', () => ({
  useProjectPermissions: () => ({ satisfiesPermission: () => true }),
}));

vi.mock('tg.ee.module/aiReview/hooks/useAiReviewActive', () => ({
  useAiReviewActive: () => false,
}));

vi.mock('tg.ee.module/aiReview/hooks/useAiReviewFeatureEnabled', () => ({
  useAiReviewFeatureEnabled: () => true,
}));

vi.mock('tg.service/http/useQueryApi', () => ({
  useApiQuery: () => ({
    data: {
      aiApproved: 'RETRANSLATE',
      humanEdited: 'MARK_OUTDATED',
      humanReviewed: 'MARK_OUTDATED',
      aiApprovedLocked: false,
      humanReviewedLocked: false,
    },
  }),
  useApiMutation: () => ({ mutate: vi.fn(), isLoading: false }),
}));

describe('SourceChangeSettings', () => {
  let root: Root | undefined;
  let container: HTMLElement;

  beforeAll(() => {
    (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;
  });

  beforeEach(() => {
    container = document.createElement('div');
    document.body.appendChild(container);
    root = createRoot(container);
    act(() => root!.render(<SourceChangeSettings />));
  });

  afterEach(() => {
    act(() => root?.unmount());
    root = undefined;
    container.remove();
  });

  it('lets long localized labels shrink without pushing out the selects', () => {
    const settings = container.querySelector<HTMLElement>(
      '[data-cy="ai-review-source-change-settings"]'
    )!;
    const rows = settings.lastElementChild as HTMLElement;
    const firstRow = rows.children[0] as HTMLElement;
    const selectColumn = firstRow.children[1] as HTMLElement;
    const selectControl = firstRow.querySelector(
      '.MuiInputBase-root'
    ) as HTMLElement;

    expect(rows.children).toHaveLength(2);
    expect(getComputedStyle(selectColumn).width).toBe('230px');
    expect(selectControl.classList.contains('MuiInputBase-fullWidth')).toBe(
      true
    );
    expect(getComputedStyle(selectControl).width).toBe('100%');
    expect(getComputedStyle(selectControl).minWidth).toBe('0px');
  });
});
