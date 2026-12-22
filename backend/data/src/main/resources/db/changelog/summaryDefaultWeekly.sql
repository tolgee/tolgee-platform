create temp table summary_default_work as
select distinct ar.author_id as user_id,
       case
           when ar.type in ('SET_TRANSLATIONS', 'SET_TRANSLATION_STATE', 'BATCH_SET_TRANSLATION_STATE')
               then 'TRANSLATIONS_TO_CHECK'
           when ar.type in ('ACCEPT_SUGGESTION', 'DECLINE_SUGGESTION') then 'SUGGESTIONS'
           else 'NEW_KEYS'
       end as notification_group
from activity_revision ar
         join user_account ua on ua.id = ar.author_id
where ua.deleted_at is null
  and ua.disabled_at is null
  and ua.summary_frequency = 'OFF'
  and ar.timestamp >= now() - interval '6 months'
  and ar.type in ('SET_TRANSLATIONS', 'SET_TRANSLATION_STATE', 'BATCH_SET_TRANSLATION_STATE',
                  'ACCEPT_SUGGESTION', 'DECLINE_SUGGESTION', 'CREATE_KEY', 'IMPORT');

-- next_summary_at stays empty: the summary scheduler sets the next Monday slot in the person's time zone.
update user_account
set summary_frequency = 'WEEKLY'
where id in (select user_id from summary_default_work);

insert into notification_setting (id, created_at, updated_at, user_id, "group", channel, enabled)
select nextval('hibernate_sequence'), now(), now(), w.user_id, w.notification_group, 'EMAIL', true
from summary_default_work w
where not exists (select 1
                  from notification_setting s
                  where s.user_id = w.user_id
                    and s."group" = w.notification_group
                    and s.channel = 'EMAIL');

drop table summary_default_work;
