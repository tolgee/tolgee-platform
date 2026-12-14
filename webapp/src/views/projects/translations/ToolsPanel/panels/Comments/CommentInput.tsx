import React, { useEffect, useId, useRef, useState } from 'react';
import {
  IconButton,
  MenuItem,
  MenuList,
  Paper,
  Popper,
  styled,
  TextField,
} from '@mui/material';
import { Send03 } from '@untitled-ui/icons-react';
import { useDebounce } from 'use-debounce';

import { useProject } from 'tg.hooks/useProject';
import { useApiQuery } from 'tg.service/http/useQueryApi';
import { AvatarImg } from 'tg.component/common/avatar/AvatarImg';
import { useUserName } from 'tg.component/common/UserName';
import { Mention } from 'tg.views/projects/translations/ToolsPanel/panels/Comments/mentions';

const MENTION_QUERY = /(?:^|\s)@([^\s@]*)$/;

const StyledTextField = styled(TextField)`
  flex-grow: 1;
  margin: 8px;
  opacity: 0.5;
  &:focus-within {
    opacity: 1;
  }
  &:focus-within .icon-button {
    color: ${({ theme }) => theme.palette.primary.main};
  }
`;

type Props = {
  value: string;
  onChange: (value: string) => void;
  onMention: (mention: Mention) => void;
  onKeyDown: (e: React.KeyboardEvent) => void;
  onSubmit: () => void;
  submitDisabled: boolean;
  autoFocus?: boolean;
};

export const CommentInput = ({
  value,
  onChange,
  onMention,
  onKeyDown,
  onSubmit,
  submitDisabled,
  autoFocus,
}: Props) => {
  const project = useProject();
  const getUserName = useUserName();
  const anchorRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLTextAreaElement>(null);
  const [caret, setCaret] = useState(0);
  const [highlighted, setHighlighted] = useState(0);
  const listId = useId();
  const [dismissed, setDismissed] = useState(false);

  useEffect(() => {
    if (autoFocus) {
      inputRef.current?.focus();
    }
  }, [autoFocus]);

  const query = MENTION_QUERY.exec(value.slice(0, caret))?.[1];
  const searching = query !== undefined && !dismissed;
  const [search] = useDebounce(query, 200);

  const usersLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/mentionable-users',
    method: 'get',
    path: { projectId: project.id },
    query: { search: search || undefined, size: 5 },
    options: { enabled: searching, keepPreviousData: true },
  });
  const pending =
    searching &&
    (search !== query ||
      usersLoadable.isPreviousData ||
      usersLoadable.isFetching);
  const users = searching ? usersLoadable.data?._embedded?.users ?? [] : [];
  const open = users.length > 0;

  const select = (user: (typeof users)[number]) => {
    const name = getUserName(user) ?? '';
    const start = caret - (query ?? '').length - 1;
    const inserted = `@${name} `;
    const newCaret = start + inserted.length;
    onChange(value.slice(0, start) + inserted + value.slice(caret));
    onMention({ id: user.id, name });
    setCaret(newCaret);
    requestAnimationFrame(() =>
      inputRef.current?.setSelectionRange(newCaret, newCaret)
    );
  };

  const handleKeyDown = (e: React.KeyboardEvent) => {
    if (e.nativeEvent.isComposing) {
      return;
    }
    if (
      e.key === 'Enter' &&
      (e.shiftKey || e.altKey || e.ctrlKey || e.metaKey)
    ) {
      onKeyDown(e);
      return;
    }
    if (pending && (e.key === 'Enter' || e.key === 'Tab')) {
      e.preventDefault();
      return;
    }
    if (!open) {
      onKeyDown(e);
      return;
    }
    const index = Math.min(highlighted, users.length - 1);
    switch (e.key) {
      case 'ArrowDown':
        setHighlighted((index + 1) % users.length);
        break;
      case 'ArrowUp':
        setHighlighted((index - 1 + users.length) % users.length);
        break;
      case 'Enter':
      case 'Tab':
        select(users[index]);
        break;
      case 'Escape':
        setDismissed(true);
        break;
      default:
        return;
    }
    e.preventDefault();
  };

  const updateCaret = () => setCaret(inputRef.current?.selectionStart ?? 0);

  return (
    <>
      <StyledTextField
        ref={anchorRef}
        inputRef={inputRef}
        multiline
        variant="outlined"
        size="small"
        value={value}
        onChange={(e) => {
          onChange(e.currentTarget.value);
          setCaret(e.currentTarget.selectionStart ?? 0);
          setHighlighted(0);
          setDismissed(false);
        }}
        onSelect={updateCaret}
        onKeyDown={handleKeyDown}
        data-cy="translations-comments-input"
        inputProps={{
          'aria-autocomplete': 'list',
          'aria-expanded': open,
          'aria-controls': open ? listId : undefined,
          'aria-activedescendant': open
            ? `${listId}-${Math.min(highlighted, users.length - 1)}`
            : undefined,
        }}
        InputProps={{
          sx: {
            padding: '8px 4px 8px 12px',
            borderRadius: '8px',
          },
          endAdornment: (
            <IconButton
              className="icon-button"
              onMouseDown={(e) => e.preventDefault()}
              onClick={onSubmit}
              disabled={submitDisabled}
              sx={{ my: '-6px', alignSelf: 'end' }}
            >
              <Send03 width={20} height={20} color="inherit" />
            </IconButton>
          ),
        }}
      />
      <Popper
        open={open}
        anchorEl={anchorRef.current}
        placement="top-start"
        sx={{ zIndex: (theme) => theme.zIndex.modal }}
      >
        <Paper elevation={4}>
          <MenuList
            dense
            id={listId}
            role="listbox"
            data-cy="comment-mention-options"
          >
            {users.map((user, i) => (
              <MenuItem
                key={user.id}
                id={`${listId}-${i}`}
                role="option"
                aria-selected={i === Math.min(highlighted, users.length - 1)}
                selected={i === Math.min(highlighted, users.length - 1)}
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => select(user)}
                data-cy="comment-mention-option"
                data-cy-user-id={user.id}
                sx={{ gap: 1 }}
              >
                <AvatarImg owner={{ ...user, type: 'USER' }} size={20} />
                {getUserName(user)}
              </MenuItem>
            ))}
          </MenuList>
        </Paper>
      </Popper>
    </>
  );
};
