import React, { useEffect, useId, useRef, useState } from 'react';
import {
  Box,
  IconButton,
  MenuItem,
  MenuList,
  Paper,
  Popper,
  styled,
} from '@mui/material';
import { Send03 } from '@untitled-ui/icons-react';
import { useDebounce } from 'use-debounce';
import { EditorState } from '@codemirror/state';
import { EditorView, KeyBinding } from '@codemirror/view';

import { useProject } from 'tg.hooks/useProject';
import { useApiQuery } from 'tg.service/http/useQueryApi';
import { AvatarImg } from 'tg.component/common/avatar/AvatarImg';
import { useUserName } from 'tg.component/common/UserName';
import { Editor } from 'tg.component/editor/Editor';
import {
  insertMention,
  mentions,
} from 'tg.views/projects/translations/ToolsPanel/panels/Comments/mentions';

const MENTION_QUERY = /(?:^|\s)@([^\s@[]*)$/;

const queryAt = (state: EditorState) => {
  const { head, empty } = state.selection.main;
  if (!empty) {
    return undefined;
  }
  const line = state.doc.lineAt(head);
  return MENTION_QUERY.exec(line.text.slice(0, head - line.from))?.[1];
};

const StyledContainer = styled('div')`
  display: flex;
  align-items: end;
  margin: 8px;
  padding: 8px 4px 8px 12px;
  border-radius: 8px;
  border: 1px solid ${({ theme }) => theme.palette.divider1};
  opacity: 0.5;
  cursor: text;
  &:focus-within {
    opacity: 1;
    border-color: ${({ theme }) => theme.palette.primary.main};
  }
  &:focus-within .icon-button {
    color: ${({ theme }) => theme.palette.primary.main};
  }
  & .cm-mention {
    color: ${({ theme }) => theme.palette.primary.main};
  }
`;

type Props = {
  value: string;
  onChange: (value: string) => void;
  onSubmit: () => void;
  submitDisabled: boolean;
  autoFocus?: boolean;
};

export const CommentInput = ({
  value,
  onChange,
  onSubmit,
  submitDisabled,
  autoFocus,
}: Props) => {
  const project = useProject();
  const getUserName = useUserName();
  const anchorRef = useRef<HTMLDivElement>(null);
  const editorRef = useRef<EditorView | null>(null);
  const [query, setQuery] = useState<string>();
  const [highlighted, setHighlighted] = useState(0);
  const listId = useId();
  const [dismissed, setDismissed] = useState(false);
  const [extensions] = useState(() => [
    mentions,
    EditorView.updateListener.of((update) => {
      if (update.docChanged) {
        setHighlighted(0);
        setDismissed(false);
      }
      if (update.docChanged || update.selectionSet) {
        setQuery(queryAt(update.state));
      }
    }),
  ]);

  useEffect(() => {
    if (autoFocus) {
      editorRef.current?.focus();
    }
  }, [autoFocus]);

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
  const index = Math.min(highlighted, users.length - 1);

  useEffect(() => {
    const content = editorRef.current?.contentDOM;
    content?.setAttribute('aria-autocomplete', 'list');
    content?.setAttribute('aria-expanded', String(open));
    const attributes = {
      'aria-controls': open ? listId : undefined,
      'aria-activedescendant': open ? `${listId}-${index}` : undefined,
    };
    Object.entries(attributes).forEach(([name, value]) =>
      value === undefined
        ? content?.removeAttribute(name)
        : content?.setAttribute(name, value)
    );
  }, [open, index, listId]);

  const select = (user: (typeof users)[number]) => {
    const view = editorRef.current!;
    const head = view.state.selection.main.head;
    insertMention(view, head - (query ?? '').length - 1, head, {
      id: user.id,
      name: getUserName(user) ?? '',
    });
    view.focus();
  };

  const shortcuts: KeyBinding[] = [
    {
      key: 'Enter',
      run: () => {
        if (pending) {
          return true;
        }
        if (open) {
          select(users[index]);
        } else {
          onSubmit();
        }
        return true;
      },
    },
    {
      key: 'Tab',
      run: () => {
        if (open && !pending) {
          select(users[index]);
        }
        return open || pending;
      },
    },
    {
      key: 'ArrowDown',
      run: () => {
        open && setHighlighted((index + 1) % users.length);
        return open;
      },
    },
    {
      key: 'ArrowUp',
      run: () => {
        open && setHighlighted((index - 1 + users.length) % users.length);
        return open;
      },
    },
    {
      key: 'Escape',
      run: () => {
        setDismissed(true);
        return true;
      },
    },
  ];

  return (
    <>
      <StyledContainer
        ref={anchorRef}
        onClick={() => editorRef.current?.focus()}
      >
        <Box flexGrow={1} minWidth={0} data-cy="translations-comments-input">
          <Editor
            mode="plain"
            value={value}
            onChange={onChange}
            autofocus={autoFocus}
            shortcuts={shortcuts}
            editorRef={editorRef}
            extensions={extensions}
          />
        </Box>
        <IconButton
          className="icon-button"
          onMouseDown={(e) => e.preventDefault()}
          onClick={onSubmit}
          disabled={submitDisabled}
          sx={{ my: '-6px' }}
        >
          <Send03 width={20} height={20} color="inherit" />
        </IconButton>
      </StyledContainer>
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
                aria-selected={i === index}
                selected={i === index}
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
