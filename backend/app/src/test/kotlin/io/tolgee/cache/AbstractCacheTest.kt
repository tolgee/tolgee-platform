package io.tolgee.cache

import io.tolgee.AbstractSpringTest
import io.tolgee.component.cache.FingerprintingCacheManager
import io.tolgee.component.machineTranslation.MtValueProvider
import io.tolgee.component.machineTranslation.TranslationParams
import io.tolgee.component.machineTranslation.providers.AwsMtValueProvider
import io.tolgee.component.machineTranslation.providers.GoogleTranslationProvider
import io.tolgee.constants.Caches
import io.tolgee.constants.MtServiceType
import io.tolgee.model.Organization
import io.tolgee.model.Permission
import io.tolgee.model.Project
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.announcement.Announcement
import io.tolgee.repository.AnnouncementRepository
import io.tolgee.repository.PermissionRepository
import io.tolgee.repository.ProjectRepository
import io.tolgee.repository.UserAccountRepository
import io.tolgee.service.AnnouncementService
import io.tolgee.service.machineTranslation.MtServiceInfo
import io.tolgee.service.organization.OrganizationService
import io.tolgee.testing.assertions.Assertions
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.cache.CacheManager
import org.springframework.cache.transaction.TransactionAwareCacheManagerProxy
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class AbstractCacheTest : AbstractSpringTest() {
  // Mocking this is necessary to avoid entering org creation logic
  // Otherwise, the org creation during initial user creation will cause everything to fail
  @Suppress("LateinitVarOverridesLateinitVar")
  @Autowired
  @MockitoBean
  override lateinit var organizationService: OrganizationService

  @Autowired
  @MockitoBean
  lateinit var userAccountRepository: UserAccountRepository

  @Suppress("LateinitVarOverridesLateinitVar")
  @Autowired
  @MockitoBean
  override lateinit var projectRepository: ProjectRepository

  @Autowired
  @MockitoBean
  lateinit var permissionRepository: PermissionRepository

  @Autowired
  @MockitoBean
  lateinit var announcementRepository: AnnouncementRepository

  @Autowired
  lateinit var announcementService: AnnouncementService

  @Autowired
  @MockitoSpyBean
  lateinit var googleTranslationProvider: GoogleTranslationProvider

  @Autowired
  @MockitoSpyBean
  lateinit var awsTranslationProvider: AwsMtValueProvider

  val unwrappedCacheManager: CacheManager
    get() =
      cacheManager
        .unwrapField(FingerprintingCacheManager::class.java, "delegate")
        .unwrapField(TransactionAwareCacheManagerProxy::class.java, "targetCacheManager")

  private fun CacheManager.unwrapField(
    clazz: Class<*>,
    field: String,
  ): CacheManager =
    clazz.getDeclaredField(field).run {
      this.isAccessible = true
      this.get(this@unwrapField) as CacheManager
    }

  private val paramsEnGoogle by lazy {
    TranslationParams(
      text = "Hello",
      textRaw = "raw-text",
      keyName = "key-name",
      sourceLanguageTag = "en",
      targetLanguageTag = "de",
      serviceInfo = MtServiceInfo(MtServiceType.GOOGLE, null),
      isBatch = false,
    )
  }

  val paramsEnAws by lazy {
    paramsEnGoogle.copy(serviceInfo = MtServiceInfo(MtServiceType.AWS, null))
  }

  @BeforeEach
  fun setup() {
    cacheManager.getCache(Caches.MACHINE_TRANSLATIONS)!!.clear()
    cacheManager.getCache(Caches.PERMISSIONS)!!.clear()
    cacheManager.getCache(Caches.DISMISSED_ANNOUNCEMENT)!!.clear()
    Mockito.clearInvocations(googleTranslationProvider, awsTranslationProvider)
  }

  @Test
  fun `caches user account`() {
    val user =
      UserAccount().apply {
        name = "Account"
        id = 10
      }
    whenever(userAccountRepository.findActive(user.id)).then { user }
    userAccountService.findDto(user.id)
    Mockito.verify(userAccountRepository, times(1)).findActive(user.id)
    userAccountService.findDto(user.id)
    Mockito.verify(userAccountRepository, times(1)).findActive(user.id)
  }

  @Test
  fun `caches project`() {
    val project = Project(id = 1)
    project.organizationOwner = Organization()
    whenever(projectRepository.find(project.id)).then { project }
    projectService.findDto(project.id)
    Mockito.verify(projectRepository, times(1)).find(project.id)
    projectService.findDto(project.id)
    Mockito.verify(projectRepository, times(1)).find(project.id)
  }

  @Test
  fun `does not cache a missing project`() {
    whenever(projectRepository.find(2)).then { null }
    projectService.findDto(2)
    projectService.findDto(2)
    Mockito.verify(projectRepository, times(2)).find(2)
  }

  @Test
  fun `caches permission by project and user`() {
    val permission = Permission(id = 1)
    whenever(permissionRepository.findOneByProjectIdAndUserIdAndOrganizationId(1, 1))
      .then { permission }
    permissionService.find(1, 1)
    Mockito
      .verify(permissionRepository, times(1))
      .findOneByProjectIdAndUserIdAndOrganizationId(1, 1)
    permissionService.find(1, 1)
    Mockito
      .verify(permissionRepository, times(1))
      .findOneByProjectIdAndUserIdAndOrganizationId(1, 1)
  }

  @Test
  fun `caches permission by organization`() {
    val permission = Permission(id = 1)
    whenever(
      permissionRepository
        .findOneByProjectIdAndUserIdAndOrganizationId(null, null, organizationId = 1),
    ).then { permission }

    permissionService.find(organizationId = 1)
    Mockito
      .verify(permissionRepository, times(1))
      .findOneByProjectIdAndUserIdAndOrganizationId(
        null,
        null,
        organizationId = 1,
      )
    permissionService.find(organizationId = 1)
    Mockito
      .verify(permissionRepository, times(1))
      .findOneByProjectIdAndUserIdAndOrganizationId(
        null,
        null,
        1,
      )
  }

  @Test
  fun `caches dismissed announcement`() {
    whenever(announcementRepository.isDismissed(1L, Announcement.FEATURE_BATCH_OPERATIONS)).then { true }

    announcementService.isAnnouncementDismissed(Announcement.FEATURE_BATCH_OPERATIONS, 1)
    announcementService.isAnnouncementDismissed(Announcement.FEATURE_BATCH_OPERATIONS, 1)

    verify(announcementRepository, times(1)).isDismissed(1L, Announcement.FEATURE_BATCH_OPERATIONS)
  }

  @Test
  fun `dismissing an announcement evicts the key it was cached under`() {
    val user = UserAccount().apply { id = 1 }
    whenever(userAccountRepository.findActive(1)).then { user }
    whenever(announcementRepository.isDismissed(1L, Announcement.FEATURE_BATCH_OPERATIONS)).then { false }
    announcementService.isAnnouncementDismissed(Announcement.FEATURE_BATCH_OPERATIONS, 1)
    Assertions.assertThat(dismissedAnnouncementCache.get(dismissedAnnouncementKey)).isNotNull

    announcementService.dismissAnnouncement(Announcement.FEATURE_BATCH_OPERATIONS, 1)

    Assertions.assertThat(dismissedAnnouncementCache.get(dismissedAnnouncementKey)).isNull()
  }

  private val dismissedAnnouncementCache get() = cacheManager.getCache(Caches.DISMISSED_ANNOUNCEMENT)!!

  private val dismissedAnnouncementKey get() = arrayListOf(Announcement.FEATURE_BATCH_OPERATIONS, 1L)

  val googleResponse = MtValueProvider.MtResult("Hello", 10)

  @Test
  fun `is caching`() {
    cacheManager.getCache("cool cache")!!.put("test", "value")
    Assertions.assertThat(cacheManager.getCache("cool cache")!!.get("test")!!.get()).isEqualTo("value")
  }

  @Test
  fun `is caching machine translations`() {
    mockGoogleResponse()
    mtServiceManager.translate(paramsEnGoogle)
    verify(googleTranslationProvider, times(1)).translate(any())
    mtServiceManager.translate(paramsEnGoogle)
    verify(googleTranslationProvider, times(1)).translate(any())
  }

  @Test
  fun `is not caching machine translations (different service)`() {
    mockGoogleResponse()
    mtServiceManager.translate(paramsEnGoogle)
    verify(googleTranslationProvider, times(1)).translate(any())
    mtServiceManager.translate(paramsEnAws)
    verify(awsTranslationProvider, times(1)).translate(any())
  }

  @Test
  fun `is not caching machine translations (different targetLang)`() {
    mockGoogleResponse()
    mtServiceManager.translate(paramsEnGoogle)
    verify(googleTranslationProvider, times(1)).translate(any())
    mtServiceManager.translate(paramsEnGoogle.copy(targetLanguageTag = "cs"))
    verify(googleTranslationProvider, times(2)).translate(any())
  }

  @Test
  fun `is not caching machine translations (different sourceLang)`() {
    mockGoogleResponse()
    mtServiceManager.translate(paramsEnGoogle)
    verify(googleTranslationProvider, times(1)).translate(any())
    mtServiceManager.translate(paramsEnGoogle.copy(sourceLanguageTag = "de"))
    verify(googleTranslationProvider, times(2)).translate(any())
  }

  private fun mockGoogleResponse() {
    doAnswer { googleResponse }.whenever(googleTranslationProvider).translate(any())
  }

  @Test
  fun `is not caching machine translations (different input)`() {
    mockGoogleResponse()
    mtServiceManager.translate(paramsEnGoogle)
    verify(googleTranslationProvider, times(1)).translate(any())
    mtServiceManager.translate(paramsEnGoogle.copy(text = "Hello!"))
    verify(googleTranslationProvider, times(2)).translate(any())
  }
}
