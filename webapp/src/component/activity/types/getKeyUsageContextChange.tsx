import { styled } from '@mui/material';

import { DiffValue } from 'tg.component/activity/types';

type UsageContextItem = { component: string; description?: string };

const StyledList = styled('span')`
  display: inline-flex;
  flex-direction: column;
  gap: ${({ theme }) => theme.spacing(0.25)};
  word-break: break-word;
  vertical-align: top;
`;

const StyledRemoved = styled('span')`
  text-decoration: line-through;
`;

const StyledAdded = styled('span')`
  color: ${({ theme }) => theme.palette.activity.added};
  margin-right: ${({ theme }) => theme.spacing(0.5)};
`;

const StyledDescription = styled('span')`
  color: ${({ theme }) => theme.palette.text.secondary};
`;

const itemKey = (item: UsageContextItem) =>
  JSON.stringify([item.component, item.description ?? '']);

const Item = ({ item }: { item: UsageContextItem }) => (
  <>
    {item.component}
    {item.description && (
      <StyledDescription>: {item.description}</StyledDescription>
    )}
  </>
);

export const getKeyUsageContextChange = (
  input?: DiffValue<UsageContextItem[] | null>
) => {
  const oldItems = input?.old ?? [];
  const newItems = input?.new ?? [];
  const oldKeys = new Set(oldItems.map(itemKey));
  const newKeys = new Set(newItems.map(itemKey));

  const removed = oldItems.filter((item) => !newKeys.has(itemKey(item)));
  const added = newItems.filter((item) => !oldKeys.has(itemKey(item)));

  return (
    <StyledList>
      {removed.map((item, i) => (
        <StyledRemoved key={`removed-${i}`}>
          <Item item={item} />
        </StyledRemoved>
      ))}
      {added.map((item, i) => (
        <span key={`added-${i}`}>
          <StyledAdded>+</StyledAdded>
          <Item item={item} />
        </span>
      ))}
    </StyledList>
  );
};
