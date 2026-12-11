import * as React from 'react';
import { Section, Text } from '@react-email/components';
import t from '../components/translate';
import ClassicLayout from '../components/layouts/ClassicLayout';
import LocalizedText from '../components/LocalizedText';
import TolgeeLink from '../components/atoms/TolgeeLink';
import If from '../components/If';
import Var from '../components/Var';

export default function CommentNotificationEmail() {
  return (
    <ClassicLayout
      subject={t.raw(
        'comment-notification-subject',
        '{authorName} {type, select, COMMENT_MENTION {mentioned you in a comment} other {replied in a comment thread}}',
        { type: 'COMMENT_MENTION', authorName: 'Anna' }
      )}
      sendReason={t.raw(
        'comment-notification-send-reason',
        "You're receiving this email because comment notifications are on in your notification settings on {instanceQualifier}.",
        { instanceQualifier: 'Tolgee' }
      )}
    >
      <Text>
        <If condition="${type == 'COMMENT_MENTION'}">
          <If.Then>
            <LocalizedText
              keyName="comment-notification-mention"
              defaultValue="<b>{authorName}</b> mentioned you in a comment on key <b>{keyName}</b> ({languageName}):"
              demoParams={{
                authorName: 'Anna',
                keyName: 'cart.total',
                languageName: 'German',
              }}
            />
          </If.Then>
          <If.Else>
            <LocalizedText
              keyName="comment-notification-reply"
              defaultValue="<b>{authorName}</b> replied in a comment thread on key <b>{keyName}</b> ({languageName}):"
              demoParams={{
                authorName: 'Anna',
                keyName: 'cart.total',
                languageName: 'German',
              }}
            />
          </If.Else>
        </If>
      </Text>
      <Section className="border-l-4 border-solid border-gray-300 pl-3">
        <Text className="whitespace-pre-wrap">
          <Var
            variable="commentText"
            demoValue="@Tom Novak is this formal enough?"
          />
        </Text>
      </Section>
      <Text>
        <TolgeeLink data-th-href="${link}" href="#">
          <LocalizedText
            keyName="comment-notification-open"
            defaultValue="Open the comment in Tolgee"
          />
        </TolgeeLink>
      </Text>
      <Text>
        <LocalizedText
          keyName="comment-notification-settings"
          defaultValue="You can turn these emails off in your <link>notification settings</link>."
          demoParams={{
            link: (c) => (
              <TolgeeLink data-th-href="${settingsLink}" href="#">
                {c}
              </TolgeeLink>
            ),
          }}
        />
      </Text>
      <Text>
        <LocalizedText
          keyName="email-signature"
          defaultValue={'Kind Regards,\nTolgee'}
        />
      </Text>
    </ClassicLayout>
  );
}
