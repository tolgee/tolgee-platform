import React from 'react';
import clsx from 'clsx';
import { Link } from 'react-router-dom';
import { Link as MuiLink, Tooltip } from '@mui/material';

import { LINKS, PARAMS } from 'tg.constants/links';
import { useProject } from 'tg.hooks/useProject';
import { useBranchFromUrlPath } from 'tg.component/branching/useBranchFromUrlPath';
import { applyBranchToUrl } from 'tg.component/branching/branchingPath';
import { queryEncode } from 'tg.hooks/useUrlSearchState';
import { KeyReferenceData } from '../types';
import { CircledLanguageIcon } from 'tg.component/languages/CircledLanguageIcon';
import { KeyName } from 'tg.component/KeyName/KeyName';

type Props = {
  data: KeyReferenceData;
};

export const KeyReference: React.FC<React.PropsWithChildren<Props>> = ({
  data,
}) => {
  const project = useProject();
  const branch = useBranchFromUrlPath();

  const href = data.exists
    ? data.activityType === 'KEY_SOFT_DELETE'
      ? LINKS.PROJECT_TRANSLATIONS_TRASH.build({
          [PARAMS.PROJECT_ID]: project.id,
        }) +
        queryEncode({
          search: data.keyName,
        })
      : LINKS.PROJECT_TRANSLATIONS_SINGLE.build({
          [PARAMS.PROJECT_ID]: project.id,
        }) +
        queryEncode({
          id: data.id,
          languages: data.languages?.map((l) => l.tag),
        })
    : undefined;

  const includedLanguages = new Set();
  const uniqueLanguages =
    data.languages?.filter((l) => {
      if (includedLanguages.has(l.tag)) {
        return false;
      } else {
        includedLanguages.add(l.tag);
        return true;
      }
    }) || [];

  const content = (
    <>
      <span className="referenceText">
        {data.namespace && (
          <span className="referencePrefix">{data.namespace}</span>
        )}
        <KeyName name={data.keyName} />
        {data.languages && ' '}
      </span>
      {uniqueLanguages.map((l, i) => (
        <React.Fragment key={i}>
          <Tooltip title={`${l.name} (${l.tag})`}>
            <span>
              <CircledLanguageIcon size={14} flag={l.flagEmoji} />
            </span>
          </Tooltip>
          {i + 1 < data.languages!.length && ' '}
        </React.Fragment>
      )) || []}
    </>
  );

  const classes = ['reference', 'referenceComposed'];
  return href ? (
    <MuiLink
      component={Link}
      to={branch ? applyBranchToUrl(href, branch) : href}
      className={clsx(classes, 'referenceLink')}
    >
      {content}
    </MuiLink>
  ) : (
    <span className={clsx(classes)}>{content}</span>
  );
};
