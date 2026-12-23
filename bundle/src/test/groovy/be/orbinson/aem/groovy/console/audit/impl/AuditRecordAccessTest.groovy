package be.orbinson.aem.groovy.console.audit.impl

import be.orbinson.aem.groovy.console.configuration.ConfigurationService
import be.orbinson.aem.groovy.console.constants.GroovyConsoleConstants
import org.apache.sling.api.SlingHttpServletRequest
import org.apache.sling.api.resource.Resource
import org.apache.sling.api.resource.ResourceResolver
import org.apache.sling.api.resource.ResourceResolverFactory
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

import static org.junit.jupiter.api.Assertions.*
import static org.mockito.Mockito.*

class AuditRecordAccessTest {

    private final DefaultAuditService service = new DefaultAuditService()
    private final ConfigurationService configuration = mock(ConfigurationService)
    private final ResourceResolverFactory factory = mock(ResourceResolverFactory)
    private final List<String> resolvedPaths = []
    private final ResourceResolver requestResolver = [getUserID: { -> "alice" }] as ResourceResolver
    private final ResourceResolver serviceResolver = [
            getResource: { String path -> resolvedPaths.add(path); null },
            delete: { Resource resource -> },
            commit: { -> },
            close: { -> }
    ] as ResourceResolver
    private final SlingHttpServletRequest request = mock(SlingHttpServletRequest)

    @BeforeEach
    void setUp() {
        inject("configurationService", configuration)
        inject("resourceResolverFactory", factory)
        when(request.resourceResolver).thenReturn(requestResolver)
        when(factory.getServiceResourceResolver(null)).thenReturn(serviceResolver)
    }

    @Test
    void deniesAnonymousEvenForOwnRecord() {
        assertNull(service.getAuditRecord(request, "alice", "2026/12/07/record"))
        assertFalse(service.deleteAuditRecord(request, "alice", "2026/12/07/record"))
        verifyNoInteractions(factory)
    }

    @Test
    void deniesOtherUsersAndPathTraversal() {
        when(configuration.hasPermission(request)).thenReturn(true)
        ["../bob/record", "2026/../../bob/record", "../../../../etc/passwd"].each { path ->
            assertNull(service.getAuditRecord(request, "alice", path))
            assertFalse(service.deleteAuditRecord(request, "alice", path))
        }
        assertNull(service.getAuditRecord(request, "bob", "2026/12/07/record"))
        assertFalse(service.deleteAuditRecord(request, "bob", "2026/12/07/record"))
        assertNull(service.getAuditRecord(request, "alice/../bob", "record"))
        assertNull(service.getAuditRecord(request, "..", "record"))
        assertNull(service.getAuditRecord(request, "bob/2026", "12/07/record"))
        assertNull(service.getAuditRecord(request, GroovyConsoleConstants.SYSTEM_USER_NAME + "/2026", "12/07/record"))
        assertNull(service.getAuditRecord(request, "alice", null))
        assertNull(service.getAuditRecord(request, null, "record"))
        verifyNoInteractions(factory)
    }

    @Test
    void permitsOwnAndAuthorizedOtherRecords() {
        when(configuration.hasPermission(request)).thenReturn(true)
        service.getAuditRecord(request, "alice", "2026/12/07/record")
        assertTrue(resolvedPaths.contains("/var/groovyconsole/audit/alice/2026/12/07/record"))

        when(configuration.displayAllAuditRecords).thenReturn(true)
        service.getAuditRecord(request, "bob", "2026/12/07/record")
        assertTrue(resolvedPaths.contains("/var/groovyconsole/audit/bob/2026/12/07/record"))
    }

    @Test
    void displayAllDoesNotAllowDeletingOtherUsersRecords() {
        when(configuration.hasPermission(request)).thenReturn(true)
        when(configuration.displayAllAuditRecords).thenReturn(true)

        assertFalse(service.deleteAuditRecord(request, "bob", "2026/12/07/record"))
        assertFalse(service.deleteAuditRecord(request, GroovyConsoleConstants.SYSTEM_USER_NAME, "2026/12/07/record"))
        verifyNoInteractions(factory)
    }

    @Test
    void scheduledJobPermissionAllowsDeletingScheduledRecordsOnly() {
        when(configuration.hasPermission(request)).thenReturn(true)
        when(configuration.hasScheduledJobPermission(request)).thenReturn(true)

        assertFalse(service.deleteAuditRecord(request, "bob", "2026/12/07/record"))
        verifyNoInteractions(factory)

        def systemUser = GroovyConsoleConstants.SYSTEM_USER_NAME
        service.deleteAuditRecord(request, systemUser, "2026/12/07/record")
        assertTrue(resolvedPaths.contains("/var/groovyconsole/audit/$systemUser/2026/12/07/record".toString()))
    }

    @Test
    void scheduledRecordsWithSlashInUserIdAreDeniedWhenAllRecordsAreDisplayed() {
        when(configuration.hasPermission(request)).thenReturn(true)
        when(configuration.displayAllAuditRecords).thenReturn(true)

        assertNull(service.getAuditRecord(request, GroovyConsoleConstants.SYSTEM_USER_NAME + "/2026", "12/07/record"))
        verifyNoInteractions(factory)
    }

    @Test
    void scheduledRecordsRequireScheduledPermissionEvenWhenAllRecordsAreDisplayed() {
        when(configuration.hasPermission(request)).thenReturn(true)
        when(configuration.displayAllAuditRecords).thenReturn(true)
        def systemUser = GroovyConsoleConstants.SYSTEM_USER_NAME
        assertNull(service.getAuditRecord(request, systemUser, "2026/12/07/record"))
        verifyNoInteractions(factory)

        when(configuration.hasScheduledJobPermission(request)).thenReturn(true)
        service.getAuditRecord(request, systemUser, "2026/12/07/record")
        assertTrue(resolvedPaths.contains("/var/groovyconsole/audit/$systemUser/2026/12/07/record".toString()))
    }

    private void inject(String name, Object value) {
        def field = DefaultAuditService.getDeclaredField(name)
        field.accessible = true
        field.set(service, value)
    }
}
