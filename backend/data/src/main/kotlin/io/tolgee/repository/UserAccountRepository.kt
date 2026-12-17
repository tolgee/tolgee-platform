package io.tolgee.repository

import io.tolgee.dtos.queryResults.UserAccountView
import io.tolgee.dtos.request.task.UserAccountFilters
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.ThirdPartyAuthType
import io.tolgee.model.views.UserAccountInProjectView
import io.tolgee.model.views.UserAccountWithOrganizationRoleView
import io.tolgee.model.views.WorkRecipientRowView
import org.springframework.context.annotation.Lazy
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.Date
import java.util.Optional

private const val USER_FILTERS = """
    (
        :#{#filters.filterId} is null
        or ua.id in :#{#filters.filterId}
    )
    and (
        :#{#filters.filterNotId} is null
        or ua.id not in :#{#filters.filterNotId}
    )
    and (
        :#{#filters.filterAgency} is null
        or p.agency.id in :#{#filters.filterAgency}
    )
"""

private const val PROJECT_PERMISSIONS_CTE = """
    with projectPermissions as (
        select
            pe.id,
            pe.user_id,
            pe.scopes,
            pe.project_id,
            pe.type,
            array_remove(array_agg(distinct pe_view.view_languages_id), null) as view_languages,
            array_remove(array_agg(distinct pe_edit.languages_id), null) as edit_languages,
            array_remove(array_agg(distinct pe_state.state_change_languages_id), null) as state_languages
        from permission pe
                 left join permission_view_languages pe_view on pe.id = pe_view.permission_id
                 left join permission_languages pe_edit on pe.id = pe_edit.permission_id
                 left join permission_state_change_languages pe_state on pe.id = pe_state.permission_id
        where pe.project_id = :projectId
        group by pe.id, pe.user_id, pe.scopes, pe.project_id, pe.type
    )"""
private const val PROJECT_PERMISSIONS_MAIN = """
    from user_account ua
        left join projectPermissions pe on pe.user_id = ua.id
        left join project p on p.id = :projectId
        left join organization o on p.organization_owner_id = o.id
        left join organization_role o_r on o_r.user_id = ua.id and o_r.organization_id = o.id
        left join permission ope on ope.organization_id = o.id
    where (
        pe.project_id= :projectId
        or o_r.user_id is not null
    ) and (
        :filterId is null
        or ua.id in :filterId
    ) and (
        (:scopes is null and :projectRoles is null)
        or (
            (
                cast(:scopes as character varying[]) && pe.scopes
                or pe.type in :projectRoles
            ) and (
                :viewLanguageId is null or
                cardinality(pe.view_languages) = 0 or
                :viewLanguageId = any(pe.view_languages)
            ) and (
                :editLanguageId is null or
                cardinality(pe.edit_languages) = 0 or
                :editLanguageId = any(pe.edit_languages)
            ) and (
                :stateLanguageId is null or
                cardinality(pe.state_languages) = 0 or
                :stateLanguageId = any(pe.state_languages)
            )
        )
        or (
            pe.id is null 
            and (
              cast(:scopes as character varying[]) && ope.scopes
              or ope.type in :projectRoles
            )
        )
        or o_r.type = 1
    ) and (
        cast(:search as text) is null
        or (
            lower(ua.name) like lower(concat('%', cast(:search as text),'%'))
            or lower(ua.username) like lower(concat('%', cast(:search as text),'%'))
        )
    )
"""

/** Lets the planner start from the project's members, not from every user of the instance. */
private const val PROJECT_MEMBER_IDS = """
    select pm.user_id from permission pm where pm.project_id = :projectId and pm.user_id is not null
    union
    select om.user_id from organization_role om
        join project op on op.organization_owner_id = om.organization_id
    where op.id = :projectId
"""

private const val MENTIONABLE_USERS = """
    , mentionable as (
        select ua.id $PROJECT_PERMISSIONS_MAIN and ua.id in ($PROJECT_MEMBER_IDS)
        union
        select members.user_id from ($PROJECT_MEMBER_IDS) members
        where exists (select 1 from project pub where pub.id = :projectId and pub.is_public)
        union
        select pc.user_id from project_contributor pc where :withContributors and pc.project_id = :projectId
    )
"""
private const val MENTIONABLE_USERS_MAIN = """
    from user_account ua
        join mentionable m on m.id = ua.id
    where ua.deleted_at is null and ua.disabled_at is null and (
        cast(:search as text) is null
        or lower(ua.name) like lower(concat('%', cast(:search as text), '%'))
        or (:searchUsername and lower(ua.username) like lower(concat('%', cast(:search as text), '%')))
    )
"""

@Repository
@Lazy
interface UserAccountRepository : JpaRepository<UserAccount, Long> {
  @Query("from UserAccount ua where ua.username = :username")
  fun findByExactUsername(username: String?): Optional<UserAccount>

  @Query("from UserAccount ua where ua.username = :username")
  fun findAllByExactUsername(username: String?): List<UserAccount>

  @Query(
    "from UserAccount ua where lower(ua.username) = lower(:username) " +
      "and ua.deletedAt is null and ua.disabledAt is null",
  )
  fun findActive(username: String): UserAccount?

  // Sign-up alias/case-insensitive duplicate guard, mirroring findActiveOrDisabled (non-deleted) so the
  // caller can still distinguish disabled accounts. The expression must stay byte-for-byte identical to the
  // user_account_normalized_email functional index, or Postgres won't use it.
  @Query(
    value = """
      select * from user_account
      where regexp_replace(lower(username), '\+[^@]*@', '@') = :normalizedEmail
        and deleted_at is null
    """,
    nativeQuery = true,
  )
  fun findNonDeletedByNormalizedEmail(normalizedEmail: String): List<UserAccount>

  @Query("from UserAccount ua where ua.id = :id and ua.deletedAt is null and ua.disabledAt is null")
  fun findActive(id: Long): UserAccount?

  @Query("from UserAccount ua where lower(ua.username) = lower(:username) and ua.deletedAt is null")
  fun findActiveOrDisabled(username: String): UserAccount?

  @Query("from UserAccount ua where ua.id = :id and ua.deletedAt is null")
  fun findActiveOrDisabled(id: Long): UserAccount?

  @Query(
    "from UserAccount ua left join fetch ua.emailVerification where ua.isInitialUser = true and ua.deletedAt is null",
  )
  fun findInitialUser(): UserAccount?

  @Modifying
  @Query(
    """update UserAccount ua 
    set 
     ua.deletedAt = :now, 
     ua.tokensValidNotBefore = :now,
     ua.password = null, 
     ua.totpKey = null, 
     ua.mfaRecoveryCodes = null,
     ua.webauthnUserHandle = null,
     ua.thirdPartyAuthId = null,
     ua.thirdPartyAuthType = null,
     ua.avatarHash = null,
     ua.username = 'former',
     ua.name = 'Former user',
     ua.isInitialUser = false
     where ua = :user
     """,
  )
  fun softDeleteUser(
    user: UserAccount,
    now: Date,
  )

  /**
   * Atomically bumps [UserAccount.totpLastUsedTimeStep] to [newTimeStep] only if the stored
   * value is currently `null` or strictly less than [newTimeStep]. This is the CAS primitive
   * behind TOTP replay prevention (RFC 6238 §5.2).
   *
   * @return `1` if the row was updated, `0` if another concurrent request already bumped at
   *         or past [newTimeStep]. Callers **must** inspect this value: a return of `0`
   *         indicates a replayed or racing OTP and must be surfaced as an authentication
   *         failure.
   */
  @Modifying
  @Query(
    """
    update UserAccount ua
       set ua.totpLastUsedTimeStep = :newTimeStep
     where ua.id = :id
       and (ua.totpLastUsedTimeStep is null or ua.totpLastUsedTimeStep < :newTimeStep)
    """,
  )
  fun updateTotpLastUsedTimeStepIfGreater(
    id: Long,
    newTimeStep: Long,
  ): Int

  @Modifying
  @Transactional
  @Query(nativeQuery = true, value = "update user_account set next_summary_at = :at where id = :id")
  fun setNextSummaryAt(
    id: Long,
    at: Date?,
  )

  @Modifying
  @Transactional
  @Query("update UserAccount ua set ua.passkeysReviewRequired = :required where ua.id = :id")
  fun setPasskeysReviewRequired(
    id: Long,
    required: Boolean,
  )

  @Modifying
  @Transactional
  @Query("update UserAccount ua set ua.webauthnUserHandle = :handle where ua.id = :id")
  fun setWebauthnUserHandle(
    id: Long,
    handle: ByteArray?,
  )

  @Query(
    """
  select new io.tolgee.dtos.queryResults.UserAccountView(
    ua.id,
    ua.username,
    ua.name,
    case when ev is not null then coalesce(ev.newEmail, ua.username) else null end,
    ua.avatarHash,
    ua.accountType,
    ua.thirdPartyAuthType,
    ua.role,
    ua.isInitialUser,
    ua.totpKey,
    case when exists (select p.id from UserPasskey p where p.userAccount.id = ua.id) then true else false end,
    ua.passkeysReviewRequired,
    ua.profileVisibility,
    ua.createdAt,
    case when ua.password is not null and ua.password <> '' then true else false end
  ) from UserAccount ua
  left join ua.emailVerification ev
  where ua.id = :userAccountId and ua.deletedAt is null and ua.disabledAt is null
  """,
  )
  fun findActiveView(userAccountId: Long): UserAccountView

  @Query(
    """
    from UserAccount ua 
      where ua.thirdPartyAuthId = :thirdPartyAuthId 
        and ua.thirdPartyAuthType = :thirdPartyAuthType
        and ua.deletedAt is null
        and ua.disabledAt is null
  """,
  )
  fun findThirdByThirdParty(
    thirdPartyAuthId: String,
    thirdPartyAuthType: ThirdPartyAuthType,
  ): UserAccount?

  @Query(
    """
    select ua from UserAccount ua 
      join OrganizationRole orl on orl.user = ua
      join Organization o on orl.organization = o
      where ua.thirdPartyAuthId = :thirdPartyAuthId
        and orl.managed = true
        and o.ssoTenant.domain = :domain
        and o.ssoTenant.enabled = true
        and o.deletedAt is null
        and ua.deletedAt is null
        and ua.disabledAt is null
  """,
  )
  fun findEnabledBySsoDomain(
    thirdPartyAuthId: String,
    domain: String,
  ): UserAccount?

  @Query(
    """
        select ua.id as id, ua.name as name, ua.username as username, mr.type as organizationRole,
          ua.totpKey as totpKey, ua.avatarHash as avatarHash, mr.managed as managed,
          ua.disabledAt as disabledAt
        from UserAccount ua
        left join ua.organizationRoles mr on mr.organization.id = :organizationId
        left join ua.permissions pp
        left join pp.project p on p.deletedAt is null
        left join p.organizationOwner o on o.id = :organizationId
        where (o is not null or mr is not null) and ((lower(ua.name)
        like lower(concat('%', cast(:search as text),'%'))
        or lower(ua.username) like lower(concat('%', cast(:search as text),'%'))) or cast(:search as text) is null)
        and ua.deletedAt is null
        and (
          ua.disabledAt is null
          or (
            mr.managed = true
            and ua.disabledBy = io.tolgee.model.enums.UserDisabledBy.ORGANIZATION
            and (
              ua.role is null
              or ua.role not in (
                io.tolgee.model.UserAccount${'$'}Role.ADMIN,
                io.tolgee.model.UserAccount${'$'}Role.SUPPORTER
              )
            )
          )
        )
        group by ua.id, mr.type, mr.managed
      """,
  )
  fun getAllInOrganization(
    organizationId: Long,
    pageable: Pageable,
    search: String,
  ): Page<UserAccountWithOrganizationRoleView>

  @Query(
    """
        select ua.id as id, ua.name as name, ua.username as username, p as directPermission,
          ua.totpKey as totpKey, orl.type as organizationRole, ua.avatarHash as avatarHash
        from UserAccount ua
        left join Project r on r.id = :projectId
        left join ua.permissions p on p.project.id = :projectId
        left join ua.organizationRoles orl on orl.organization = r.organizationOwner
        where r.id = :projectId
        and (p is not null or orl is not null)
        and (:exceptUserId is null or ua.id <> :exceptUserId)
        and ((lower(ua.name)
        like lower(concat('%', cast(:search as text),'%'))
        or lower(ua.username) like lower(concat('%', cast(:search as text),'%'))) or cast(:search as text) is null)
        and ua.deletedAt is null
        and ua.disabledAt is null
        and $USER_FILTERS
    """,
  )
  fun getAllInProject(
    projectId: Long,
    pageable: Pageable,
    search: String? = "",
    exceptUserId: Long? = null,
    filters: UserAccountFilters,
  ): Page<UserAccountInProjectView>

  @Query(
    """
    select ua
    from UserAccount ua
    left join ua.organizationRoles orl
    where orl is null
      and ua.deletedAt is null
  """,
  )
  fun findAllWithoutAnyOrganization(pageable: Pageable): Page<UserAccount>

  @Query(
    """
    select ua.id
    from UserAccount ua
    left join ua.organizationRoles orl
    where orl is null
      and ua.deletedAt is null
  """,
  )
  fun findAllWithoutAnyOrganizationIds(): List<Long>

  @Query(
    """
    from UserAccount userAccount
    where ((lower(userAccount.name)
      like lower(concat('%', cast(:search as text),'%')) 
      or lower(userAccount.username) like lower(concat('%', cast(:search as text),'%'))) or cast(:search as text) is null)
      and userAccount.deletedAt is null
  """,
  )
  fun findAllWithDisabledPaged(
    search: String?,
    pageable: Pageable,
  ): Page<UserAccount>

  @Query(
    value = """
    select ua from UserAccount ua where id in (:ids)
  """,
  )
  fun getAllByIdsIncludingDeleted(ids: Set<Long>): MutableList<UserAccount>

  @Query(
    value = """
    select count(ua) from UserAccount ua where ua.disabledAt is null and ua.deletedAt is null and ua.isDemo = false
  """,
  )
  fun countAllEnabled(): Long

  @Query(
    """
    from UserAccount ua
    left join fetch ua.emailVerification
    left join fetch ua.permissions
    where ua.id = :id
  """,
  )
  fun findWithFetchedEmailVerificationAndPermissions(id: Long): UserAccount?

  @Query(
    """
    from UserAccount ua 
    left join fetch ua.emailVerification
    left join fetch ua.permissions
    where ua.username in :usernames and ua.deletedAt is null
  """,
  )
  fun findActiveWithFetchedDataByUserNames(usernames: List<String>): List<UserAccount>

  @Query(
    """
    from UserAccount ua 
    left join fetch ua.organizationRoles
    where ua.username in :usernames and ua.deletedAt is null and ua.isDemo = true
  """,
  )
  fun findDemoByUsernames(usernames: List<String>): List<UserAccount>

  @Query(
    nativeQuery = true,
    value =
      PROJECT_PERMISSIONS_CTE + """
    select ua.id as "userId", o_r.type as "organizationRole", pe.id as "permissionId", pe.type as "permissionType",
        array_to_string(pe.scopes, ',') as "scopes",
        array_to_string(pe.edit_languages, ',') as "editLanguages",
        array_to_string(pe.state_languages, ',') as "stateLanguages",
        array_to_string(pe.view_languages, ',') as "viewLanguages",
        ua.summary_frequency as "summaryFrequency"
    from user_account ua
        left join projectPermissions pe on pe.user_id = ua.id
        left join project p on p.id = :projectId
        left join organization_role o_r on o_r.user_id = ua.id and o_r.organization_id = p.organization_owner_id
    where ua.id in ($PROJECT_MEMBER_IDS)
        and (pe.project_id = :projectId or o_r.user_id is not null)
        and ua.deleted_at is null and ua.disabled_at is null
        and (cast(:userId as bigint) is null or ua.id = :userId)
    """,
  )
  fun findWorkRecipientRows(
    projectId: Long,
    userId: Long?,
  ): List<WorkRecipientRowView>

  @Query(
    nativeQuery = true,
    value = PROJECT_PERMISSIONS_CTE + MENTIONABLE_USERS + "select ua.id" + MENTIONABLE_USERS_MAIN + "and ua.id in :ids",
  )
  fun findMentionableUserIdsAmong(
    projectId: Long,
    filterId: Collection<Long>,
    scopes: String?,
    projectRoles: Collection<String>,
    viewLanguageId: Long?,
    editLanguageId: Long?,
    stateLanguageId: Long?,
    withContributors: Boolean,
    search: String?,
    searchUsername: Boolean,
    ids: Collection<Long>,
  ): List<Long>

  @Query(
    nativeQuery = true,
    value =
      PROJECT_PERMISSIONS_CTE + MENTIONABLE_USERS + "select ua.id" + MENTIONABLE_USERS_MAIN +
        "order by lower(ua.name), ua.id",
    countQuery = PROJECT_PERMISSIONS_CTE + MENTIONABLE_USERS + "select count(ua.id)" + MENTIONABLE_USERS_MAIN,
  )
  fun findMentionableUserIds(
    projectId: Long,
    filterId: Collection<Long>,
    scopes: String?,
    projectRoles: Collection<String>,
    viewLanguageId: Long?,
    editLanguageId: Long?,
    stateLanguageId: Long?,
    withContributors: Boolean,
    search: String?,
    searchUsername: Boolean,
    pageable: Pageable,
  ): Page<Long>

  @Query(
    nativeQuery = true,
    value = PROJECT_PERMISSIONS_CTE + "select ua.id" + PROJECT_PERMISSIONS_MAIN,
    countQuery = PROJECT_PERMISSIONS_CTE + "select count(ua.id)" + PROJECT_PERMISSIONS_MAIN,
  )
  fun findUsersWithMinimalPermissions(
    filterId: Collection<Long>,
    scopes: String?,
    projectRoles: Collection<String>,
    projectId: Long,
    viewLanguageId: Long?,
    editLanguageId: Long?,
    stateLanguageId: Long?,
    search: String?,
    pageable: Pageable,
  ): Page<Long>
}
