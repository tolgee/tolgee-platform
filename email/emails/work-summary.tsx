import * as React from 'react';
import { Heading, Link, Section, Text } from '@react-email/components';
import t from '../components/translate';
import ClassicLayout from '../components/layouts/ClassicLayout';
import LocalizedText from '../components/LocalizedText';
import TolgeeLink from '../components/atoms/TolgeeLink';
import If from '../components/If';
import For from '../components/For';
import Var from '../components/Var';

export default function WorkSummaryEmail() {
  return (
    <ClassicLayout
      subject={t.raw('work-summary-subject', 'Work waiting for you')}
      sendReason={t.raw(
        'work-summary-send-reason',
        "You're receiving this email because the summary email is on in your notification settings on {instanceQualifier}.",
        { instanceQualifier: 'Tolgee' }
      )}
      extra={
        <LocalizedText
          keyName="work-summary-unsubscribe"
          defaultValue="<link>Unsubscribe</link> from the summary email."
          demoParams={{
            link: (c) => (
              <Link
                className="text-inherit underline"
                data-th-href="${unsubscribeLink}"
                href="#"
              >
                {c}
              </Link>
            ),
          }}
        />
      }
    >
      <Text style={{ margin: '0' }}>
        <LocalizedText
          keyName="work-summary-greetings"
          defaultValue="Hello {recipientName}, here is the work waiting for you."
          demoParams={{ recipientName: 'Bob' }}
        />
      </Text>
      <For each="project : ${projects}" demoIterations={2}>
        <Section className="mt-6">
          <Heading as="h3" className="text-base m-0">
            <Var variable="project.name" demoValue="Mobile app" />
          </Heading>
          <For each="line : ${project.lines}" demoIterations={2}>
            <Text className="my-1">
              <TolgeeLink data-th-href="${line.link}" href="#">
                <If condition="${line.type == 'NEW_KEYS'}">
                  <If.Then>
                    <LocalizedText
                      keyName="work-summary-new-keys"
                      defaultValue="{line__number, plural, one {# new key} other {# new keys}}"
                      demoParams={{ line__number: 5 }}
                    />
                  </If.Then>
                </If>
                <If condition="${line.type == 'TRANSLATIONS_TO_CHECK'}">
                  <If.Then>
                    <LocalizedText
                      keyName="work-summary-translations-to-check"
                      defaultValue="{line__number, plural, one {# string to check} other {# strings to check}}"
                      demoParams={{ line__number: 14 }}
                    />
                  </If.Then>
                </If>
                <If condition="${line.type == 'COMMENT_ADDED'}">
                  <If.Then>
                    <LocalizedText
                      keyName="work-summary-comments"
                      defaultValue="{line__number, plural, one {# new comment} other {# new comments}}"
                      demoParams={{ line__number: 4 }}
                    />
                  </If.Then>
                </If>
                <If condition="${line.type == 'SUGGESTIONS'}">
                  <If.Then>
                    <LocalizedText
                      keyName="work-summary-suggestions"
                      defaultValue="{line__number, plural, one {# suggestion to decide} other {# suggestions to decide}}"
                      demoParams={{ line__number: 3 }}
                    />
                  </If.Then>
                </If>
              </TolgeeLink>
              <If condition="${!line.reasons.isEmpty()}">
                <If.Then>
                  <span>: </span>
                </If.Then>
              </If>
              <For
                each="reason, reasonStat : ${line.reasons}"
                demoIterations={2}
              >
                <span>
                  <If condition="${reason.type == 'OUTDATED'}">
                    <If.Then>
                      <If condition="${reason.number == line.number}">
                        <If.Then>
                          <LocalizedText
                            keyName="work-summary-reason-outdated-only"
                            defaultValue="outdated"
                          />
                        </If.Then>
                        <If.Else>
                          <LocalizedText
                            keyName="work-summary-reason-outdated"
                            defaultValue="{reason__number, plural, one {# outdated} other {# outdated}}"
                            demoParams={{ reason__number: 6 }}
                          />
                        </If.Else>
                      </If>
                    </If.Then>
                  </If>
                  <If condition="${reason.type == 'QA_ISSUE'}">
                    <If.Then>
                      <If condition="${reason.number == line.number}">
                        <If.Then>
                          <LocalizedText
                            keyName="work-summary-reason-qa-issue-only"
                            defaultValue="QA issues"
                          />
                        </If.Then>
                        <If.Else>
                          <LocalizedText
                            keyName="work-summary-reason-qa-issue"
                            defaultValue="{reason__number, plural, one {# QA issue} other {# QA issues}}"
                            demoParams={{ reason__number: 6 }}
                          />
                        </If.Else>
                      </If>
                    </If.Then>
                  </If>
                  <If condition="${reason.type == 'LOW_SCORE'}">
                    <If.Then>
                      <If condition="${reason.number == line.number}">
                        <If.Then>
                          <LocalizedText
                            keyName="work-summary-reason-low-score-only"
                            defaultValue="low score"
                          />
                        </If.Then>
                        <If.Else>
                          <LocalizedText
                            keyName="work-summary-reason-low-score"
                            defaultValue="{reason__number, plural, one {# low score} other {# low score}}"
                            demoParams={{ reason__number: 6 }}
                          />
                        </If.Else>
                      </If>
                    </If.Then>
                  </If>
                  <If condition="${reason.type == 'NOT_REVIEWED'}">
                    <If.Then>
                      <If condition="${reason.number == line.number}">
                        <If.Then>
                          <LocalizedText
                            keyName="work-summary-reason-not-reviewed-only"
                            defaultValue="not reviewed"
                          />
                        </If.Then>
                        <If.Else>
                          <LocalizedText
                            keyName="work-summary-reason-not-reviewed"
                            defaultValue="{reason__number, plural, one {# not reviewed} other {# not reviewed}}"
                            demoParams={{ reason__number: 6 }}
                          />
                        </If.Else>
                      </If>
                    </If.Then>
                  </If>

                  <If condition="${!reasonStat.last}">
                    <If.Then>
                      <span>, </span>
                    </If.Then>
                  </If>
                </span>
              </For>
            </Text>
          </For>
        </Section>
      </For>
      <Text>
        <LocalizedText
          keyName="work-summary-settings"
          defaultValue="You can change how often you get this email in your <link>notification settings</link>."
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
