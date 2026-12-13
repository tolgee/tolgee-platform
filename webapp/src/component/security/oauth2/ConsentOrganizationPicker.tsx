import React, { useRef, useState } from 'react';
import { T, useTranslate } from '@tolgee/react';
import {
  Box,
  FormControlLabel,
  Radio,
  RadioGroup,
  styled,
} from '@mui/material';

import { ArrowDropDown } from 'tg.component/CustomIcons';
import { FakeInput } from 'tg.component/FakeInput';
import { TextField } from 'tg.component/common/TextField';
import { OrganizationPopover } from 'tg.component/organizationSwitch/OrganizationPopover';
import { StyledSectionTitle } from 'tg.component/security/oauth2/ConsentPermissions';
import {
  ConsentOrganization,
  OrganizationChoice,
} from 'tg.component/security/oauth2/consentProjectChoice';

const StyledSelect = styled(Box)`
  display: grid;
  margin-left: ${({ theme }) => theme.spacing(4)};
`;

const StyledName = styled('div')`
  font-weight: 500;
  margin-top: ${({ theme }) => theme.spacing(1)};
`;

type Props = {
  value: OrganizationChoice;
  onChange: (value: OrganizationChoice) => void;
  defaultOrganization?: ConsentOrganization;
  hasOneOrganization: boolean;
};

export const ConsentOrganizationPicker: React.FC<Props> = ({
  value,
  onChange,
  defaultOrganization,
  hasOneOrganization,
}) => {
  const { t } = useTranslate();
  const anchorEl = useRef<HTMLDivElement>(null);
  const [open, setOpen] = useState(false);
  const [organization, setOrganization] = useState(
    value.kind === 'one' ? value.organization : defaultOrganization
  );

  const select = (selected: ConsentOrganization) => {
    setOpen(false);
    setOrganization(selected);
    onChange({ kind: 'one', organization: selected });
  };

  return (
    <Box data-cy="oauth2-consent-organization">
      <StyledSectionTitle>
        <T
          keyName="oauth2_consent_organization_title"
          defaultValue="Organization"
        />
      </StyledSectionTitle>
      {hasOneOrganization ? (
        <StyledName data-cy="oauth2-consent-organization-name">
          {organization?.name}
        </StyledName>
      ) : (
        <RadioGroup
          value={value.kind}
          onChange={(e) =>
            onChange(
              e.target.value === 'one' && organization
                ? { kind: 'one', organization }
                : { kind: 'all' }
            )
          }
        >
          <FormControlLabel
            value="one"
            disabled={!organization}
            control={
              <Radio
                data-cy="oauth2-consent-organization-choice"
                data-cy-choice="one"
              />
            }
            label={
              <T
                keyName="oauth2_consent_single_organization_option"
                defaultValue="A single organization"
              />
            }
          />
          {value.kind === 'one' && organization && (
            <StyledSelect>
              <TextField
                variant="outlined"
                value={organization.name}
                data-cy="oauth2-consent-organization-select"
                inputProps={{
                  'data-cy': 'oauth2-consent-organization-select-input',
                }}
                minHeight={false}
                label={t('oauth2_consent_organization_title', 'Organization')}
                InputProps={{
                  onClick: () => setOpen(true),
                  onKeyDown: (e) => {
                    if (e.key !== 'Enter' && e.key !== ' ') return;
                    e.preventDefault();
                    setOpen(true);
                  },
                  ref: anchorEl,
                  fullWidth: true,
                  sx: { cursor: 'pointer' },
                  readOnly: true,
                  inputComponent: FakeInput,
                  margin: 'dense',
                  endAdornment: <ArrowDropDown />,
                }}
              />
              <OrganizationPopover
                open={open}
                onClose={() => setOpen(false)}
                onSelect={select}
                anchorEl={anchorEl.current!}
                selected={organization}
              />
            </StyledSelect>
          )}
          <FormControlLabel
            value="all"
            control={
              <Radio
                data-cy="oauth2-consent-organization-choice"
                data-cy-choice="all"
              />
            }
            label={
              <T
                keyName="oauth2_consent_all_organizations_option"
                defaultValue="All organizations"
              />
            }
          />
        </RadioGroup>
      )}
    </Box>
  );
};
