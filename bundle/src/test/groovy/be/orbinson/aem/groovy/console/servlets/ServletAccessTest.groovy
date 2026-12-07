package be.orbinson.aem.groovy.console.servlets

import be.orbinson.aem.groovy.console.audit.AuditService
import be.orbinson.aem.groovy.console.configuration.ConfigurationService
import org.apache.sling.api.SlingHttpServletRequest
import org.apache.sling.api.SlingHttpServletResponse
import org.junit.jupiter.api.Test

import static org.mockito.Mockito.*

class ServletAccessTest {

    @Test
    void newlyGuardedMethodsRejectAnonymousBeforeReadingParameters() {
        def configuration = mock(ConfigurationService)
        def request = mock(SlingHttpServletRequest)
        def response = mock(SlingHttpServletResponse)
        def auditService = mock(AuditService)
        def audit = new AuditServlet()
        def jobs = new ScheduledJobsServlet()
        def save = new ScriptSavingServlet()
        def download = new ScriptDownloadServlet()
        def services = new ServicesListServlet()

        [audit, jobs, save, download, services].each { servlet ->
            inject(servlet, "configurationService", configuration)
        }
        inject(download, "auditService", auditService)

        audit.doGet(request, response)
        audit.doDelete(request, response)
        jobs.doGet(request, response)
        save.doPost(request, response)
        download.doGet(request, response)
        services.doGet(request, response)

        verify(response, times(6)).setStatus(403)
        verify(request, never()).getParameter(anyString())
        verifyNoInteractions(auditService)
    }

    @Test
    void permittedDownloadStillUsesRequestAwareAuditLookup() {
        def configuration = mock(ConfigurationService)
        def request = mock(SlingHttpServletRequest)
        def response = mock(SlingHttpServletResponse)
        def auditService = mock(AuditService)
        def download = new ScriptDownloadServlet()
        inject(download, "configurationService", configuration)
        inject(download, "auditService", auditService)
        when(configuration.hasPermission(request)).thenReturn(true)
        when(request.getParameter("userId")).thenReturn("someone-else")
        when(request.getParameter("script")).thenReturn("2026/12/07/record")

        download.doGet(request, response)

        verify(auditService).getAuditRecord(request, "someone-else", "2026/12/07/record")
        verify(response).setStatus(400)
    }

    private static void inject(Object target, String name, Object value) {
        def field = target.class.getDeclaredField(name)
        field.accessible = true
        field.set(target, value)
    }
}
