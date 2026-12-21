package io.tolgee.service.organization

import io.tolgee.constants.Caches
import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.UserAccountDto
import io.tolgee.dtos.cacheable.UserOrganizationRoleDto
import io.tolgee.dtos.cacheable.isAdmin
import io.tolgee.dtos.cacheable.isSupporterOrAdmin
import io.tolgee.dtos.request.organization.SetOrganizationRoleDto
import io.tolgee.dtos.request.validators.exceptions.ValidationException
import io.tolgee.events.OnBeforeOrganizationSeatIncrease
import io.tolgee.exceptions.NotFoundException
import io.tolgee.exceptions.PermissionException
import io.tolgee.model.Invitation
import io.tolgee.model.Organization
import io.tolgee.model.OrganizationRole
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.OrganizationRoleType
import io.tolgee.model.enums.Scope
import io.tolgee.model.enums.UserDisabledBy
import io.tolgee.model.isSupporterOrAdmin
import io.tolgee.repository.OrganizationRepository
import io.tolgee.repository.OrganizationRoleRepository
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.project.ProjectService
import io.tolgee.service.security.PermissionService
import io.tolgee.service.security.UserAccountService
import io.tolgee.service.security.UserPreferencesService
import io.tolgee.util.Logging
import io.tolgee.util.logger
import org.springframework.cache.CacheManager
import org.springframework.cache.annotation.CacheEvict
import org.springframework.cache.annotation.Cacheable
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Lazy
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Suppress("SelfReferenceConstructorParameter")
class OrganizationRoleService(
  private val organizationRoleRepository: OrganizationRoleRepository,
  private val authenticationFacade: AuthenticationFacade,
  private val userAccountService: UserAccountService,
  @param:Lazy
  private val permissionService: PermissionService,
  private val organizationRepository: OrganizationRepository,
  @param:Lazy
  private val userPreferencesService: UserPreferencesService,
  @param:Lazy
  private val projectService: ProjectService,
  @param:Lazy
  private val self: OrganizationRoleService,
  private val cacheManager: CacheManager,
  private val applicationEventPublisher: ApplicationEventPublisher,
) : Logging {
  fun canUserViewStrict(
    userId: Long,
    organizationId: Long,
  ) = this.organizationRepository.canUserView(userId, organizationId)

  fun checkUserCanViewOrPublic(organizationId: Long) {
    if (canUserViewOrPublic(authenticationFacade.authenticatedUser, organizationId)) {
      return
    }
    throw PermissionException(Message.USER_CANNOT_VIEW_THIS_ORGANIZATION)
  }

  fun canUserViewOrPublic(
    userId: Long,
    organizationId: Long,
  ): Boolean {
    val user = userAccountService.findDto(userId) ?: return false
    if (authenticationFacade.isServerRoleSuspendedFor(userId)) return canUserViewStrictOrPublic(userId, organizationId)
    return canUserViewOrPublic(user, organizationId)
  }

  fun canUserViewOrPublic(
    user: UserAccountDto,
    organizationId: Long,
  ): Boolean {
    if (user.isSupporterOrAdmin()) {
      return organizationRepository.find(organizationId) != null
    }
    return canUserViewStrictOrPublic(user.id, organizationId)
  }

  fun canUserViewAtLeastMember(
    user: UserAccountDto,
    organizationId: Long,
  ): Boolean = user.isSupporterOrAdmin() || hasAnyOrganizationRole(user.id, organizationId)

  fun canUserViewStrictOrPublic(
    userId: Long,
    organizationId: Long,
  ): Boolean = canUserViewStrict(userId, organizationId) || projectService.hasPublicProjects(organizationId)

  fun checkUserCanView(organizationId: Long) {
    checkUserCanView(
      authenticationFacade.authenticatedUser,
      organizationId,
    )
  }

  private fun checkUserCanView(
    user: UserAccountDto,
    organizationId: Long,
  ) {
    if (!user.isSupporterOrAdmin() &&
      !canUserViewStrict(
        user.id,
        organizationId,
      )
    ) {
      throw PermissionException(Message.USER_CANNOT_VIEW_THIS_ORGANIZATION)
    }
  }

  fun checkOrganizationScopes(
    organizationId: Long,
    scopes: Collection<Scope>,
    message: Message,
  ) {
    val user = authenticationFacade.authenticatedUser
    if (getOrganizationScopes(user.id, organizationId).containsAll(scopes)) {
      return
    }
    if (!user.isAdmin()) {
      throw PermissionException(message)
    }
    logger.info(
      "Use of admin privileges: user#{} failed local security checks for org#{} - bypassing {}",
      user.id,
      organizationId,
      scopes,
    )
  }

  fun currentUserHoldsScopesOrIsAdmin(
    organizationId: Long,
    scopes: Collection<Scope>,
  ): Boolean {
    val user = authenticationFacade.authenticatedUser
    return user.isAdmin() || getOrganizationScopes(user.id, organizationId).containsAll(scopes)
  }

  fun getOrganizationScopes(
    userId: Long,
    organizationId: Long,
  ): Set<Scope> {
    return findType(userId, organizationId)?.availableScopes?.toSet() ?: emptySet()
  }

  fun hasAnyOrganizationRole(
    userId: Long,
    organizationId: Long,
  ): Boolean = findType(userId, organizationId) != null

  fun find(id: Long): OrganizationRole? {
    return organizationRoleRepository.findById(id).orElse(null)
  }

  fun getType(
    userId: Long,
    organizationId: Long,
  ): OrganizationRoleType {
    return self.findType(userId, organizationId)
      ?: throw PermissionException(Message.USER_IS_NOT_MEMBER_OF_ORGANIZATION)
  }

  fun getType(organizationId: Long): OrganizationRoleType {
    return self.getType(authenticationFacade.authenticatedUser.id, organizationId)
  }

  fun findType(organizationId: Long): OrganizationRoleType? {
    return self.findType(authenticationFacade.authenticatedUser.id, organizationId)
  }

  fun findType(
    userId: Long,
    organizationId: Long,
  ): OrganizationRoleType? {
    return self.getDto(organizationId, userId).type
  }

  @Cacheable(Caches.ORGANIZATION_ROLES, key = "{#organizationId, #userId}")
  fun getDto(
    organizationId: Long,
    userId: Long,
  ): UserOrganizationRoleDto {
    val entity = organizationRoleRepository.findOneByUserIdAndOrganizationId(userId, organizationId)
    return UserOrganizationRoleDto.fromEntity(userId, entity)
  }

  fun getManagedBy(userId: Long): Organization? {
    return organizationRoleRepository.findOneByUserIdAndManagedIsTrue(userId)?.organization
  }

  @CacheEvict(Caches.ORGANIZATION_ROLES, key = "{#organization.id, #user.id}")
  fun setManaged(
    user: UserAccount,
    organization: Organization,
    managed: Boolean,
  ) {
    val role =
      organizationRoleRepository.findOneByUserIdAndOrganizationId(user.id, organization.id)
        ?: throw NotFoundException(Message.USER_IS_NOT_MEMBER_OF_ORGANIZATION)
    role.managed = managed
    organizationRoleRepository.save(role)
  }

  @CacheEvict(Caches.ORGANIZATION_ROLES, key = "{#organization.id, #user.id}")
  @Transactional
  fun grantRoleToUser(
    user: UserAccount,
    organization: Organization,
    organizationRoleType: OrganizationRoleType,
  ) {
    val managedBy = getManagedBy(user.id)
    if (managedBy != null && managedBy.id != organization.id) {
      throw ValidationException(Message.USER_IS_MANAGED_BY_ORGANIZATION)
    }
    OrganizationRole(user = user, organization = organization, type = organizationRoleType)
      .let {
        organization.memberRoles.add(it)
        user.organizationRoles.add(it)
        organizationRoleRepository.save(it)
      }
  }

  fun leave(organizationId: Long) {
    self.removeUser(authenticationFacade.authenticatedUser.id, organizationId)
  }

  @Transactional
  fun removeUser(
    userId: Long,
    organizationId: Long,
  ) {
    if (isManagedBy(userId, organizationId)) {
      throw ValidationException(Message.USER_IS_MANAGED_BY_ORGANIZATION)
    }
    val user = userAccountService.findActiveOrDisabled(userId) ?: throw NotFoundException()
    if (isHiddenFromOrganizationByDisable(user, organizationId)) {
      throw NotFoundException()
    }

    removeFromOrganization(userId, organizationId)
  }

  @Transactional
  fun disableUser(
    userId: Long,
    organizationId: Long,
  ) {
    checkManagedBy(userId, organizationId)

    userAccountService.disable(userId, UserDisabledBy.ORGANIZATION)
  }

  @Transactional
  fun enableUser(
    userId: Long,
    organizationId: Long,
  ) {
    checkManagedBy(userId, organizationId)

    val becameEnabled = userAccountService.enable(userId, UserDisabledBy.ORGANIZATION)

    // Published after the enable but before commit, so the listener's own transaction still counts the
    // organization without this user and has to add the seat being taken.
    if (becameEnabled) {
      applicationEventPublisher.publishEvent(OnBeforeOrganizationSeatIncrease(this, organizationId))
    }
  }

  private fun isManagedBy(
    userId: Long,
    organizationId: Long,
  ): Boolean = getManagedBy(userId)?.id == organizationId

  private fun checkManagedBy(
    userId: Long,
    organizationId: Long,
  ) {
    if (!isManagedBy(userId, organizationId)) {
      throw ValidationException(Message.USER_IS_NOT_MANAGED_BY_ORGANIZATION)
    }
  }

  private fun removeFromOrganization(
    userId: Long,
    organizationId: Long,
  ) {
    val role = organizationRoleRepository.findOneByUserIdAndOrganizationId(userId, organizationId)
    role?.let { organizationRoleRepository.delete(it) }
    val permissions = permissionService.removeAllProjectInOrganization(organizationId, userId)

    if (role == null && permissions.isEmpty()) {
      throw NotFoundException(Message.USER_IS_NOT_MEMBER_OF_ORGANIZATION)
    }

    userPreferencesService.refreshPreferredOrganization(userId)
    evictCache(organizationId, userId)
  }

  fun onOrganizationDelete(organization: Organization) {
    organizationRoleRepository.deleteByOrganization(organization)
  }

  fun grantMemberRoleToUser(
    user: UserAccount,
    organization: Organization,
  ) {
    self.grantRoleToUser(user, organization, organizationRoleType = OrganizationRoleType.MEMBER)
  }

  fun grantMaintainerRoleToUser(
    user: UserAccount,
    organization: Organization,
  ) {
    self.grantRoleToUser(user, organization, organizationRoleType = OrganizationRoleType.MAINTAINER)
  }

  fun grantOwnerRoleToUser(
    user: UserAccount,
    organization: Organization,
  ) {
    self.grantRoleToUser(user, organization, organizationRoleType = OrganizationRoleType.OWNER)
  }

  fun setMemberRole(
    organizationId: Long,
    userId: Long,
    dto: SetOrganizationRoleDto,
  ) {
    val user = userAccountService.findActiveOrDisabled(userId) ?: throw NotFoundException()
    if (isHiddenFromOrganizationByDisable(user, organizationId)) {
      throw NotFoundException()
    }
    organizationRoleRepository.findOneByUserIdAndOrganizationId(user.id, organizationId)?.let {
      it.type = dto.roleType
      organizationRoleRepository.save(it)
    } ?: throw ValidationException(Message.USER_IS_NOT_MEMBER_OF_ORGANIZATION)
    evictCache(organizationId, userId)
  }

  /** Keep in step with the disabled-member arm of [io.tolgee.repository.UserAccountRepository.getAllInOrganization]. */
  private fun isHiddenFromOrganizationByDisable(
    user: UserAccount,
    organizationId: Long,
  ): Boolean {
    if (user.disabledAt == null) return false
    if (user.isSupporterOrAdmin()) return true
    return user.disabledBy != UserDisabledBy.ORGANIZATION || !isManagedBy(user.id, organizationId)
  }

  fun createForInvitation(
    invitation: Invitation,
    type: OrganizationRoleType,
    organization: Organization,
  ): OrganizationRole {
    return OrganizationRole(invitation = invitation, type = type, organization = organization).let {
      organizationRoleRepository.save(it)
    }
  }

  fun acceptInvitation(
    organizationRole: OrganizationRole,
    userAccount: UserAccount,
  ) {
    organizationRole.invitation = null
    organizationRole.user = userAccount
    organizationRoleRepository.save(organizationRole)
    // switch user to the organization when accepted invitation
    organizationRole.organization?.let {
      userPreferencesService.setPreferredOrganization(it, userAccount)
      evictCache(it.id, userAccount.id)
    }
  }

  fun isLastEnabledOwner(
    organizationId: Long,
    userId: Long,
  ): Boolean {
    if (findType(userId, organizationId) != OrganizationRoleType.OWNER) return false
    return organizationRoleRepository.countEnabledOwnersExcludingUser(organizationId, userId) == 0L
  }

  fun saveAll(organizationRoles: List<OrganizationRole>) {
    organizationRoleRepository.saveAll(organizationRoles)
    organizationRoles.forEach {
      evictForRole(it)
    }
  }

  private fun evictForRole(it: OrganizationRole) {
    val organizationId = it.organization?.id
    val userId = it.user?.id
    if (organizationId != null && userId != null) {
      evictCache(organizationId, userId)
    }
  }

  fun evictCache(
    organizationId: Long,
    userId: Long,
  ) {
    val cache = cacheManager.getCache(Caches.ORGANIZATION_ROLES)
    cache?.evict(arrayListOf(organizationId, userId))
  }

  @Transactional
  fun getOwners(organization: Organization): List<UserAccount> {
    return organizationRoleRepository.getOwners(organization)
  }
}
