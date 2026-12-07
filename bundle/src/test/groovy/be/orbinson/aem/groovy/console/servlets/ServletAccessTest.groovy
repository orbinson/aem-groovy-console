package be.orbinson.aem.groovy.console.servlets

import be.orbinson.aem.groovy.console.audit.AuditService
import be.orbinson.aem.groovy.console.configuration.ConfigurationService
import org.apache.sling.api.SlingHttpServletRequest
import org.apache.sling.api.SlingHttpServletResponse
import org.apache.sling.event.jobs.JobManager
import org.junit.jupiter.api.Test

import javax.servlet.DispatcherType

import static org.junit.jupiter.api.Assertions.assertTrue
import static org.mockito.Mockito.*

class ServletAccessTest {

    @Test
    void consoleServletsRejectAnonymousForAllDispatchTypes() {
        def configuration = mock(ConfigurationService)
        def request = mock(SlingHttpServletRequest)
        def response = mock(SlingHttpServletResponse)
        def auditService = mock(AuditService)
        def audit = new AuditServlet()
        def jobs = new ScheduledJobsServlet()
        def save = new ScriptSavingServlet()
        def download = new ScriptDownloadServlet()
        def services = new ServicesListServlet()
        def post = new ScriptPostServlet()
        def replicate = new ReplicateScriptServlet()

        [audit, jobs, save, download, services, post, replicate].each { servlet ->
            inject(servlet, "configurationService", configuration)
        }
        inject(download, "auditService", auditService)

        [DispatcherType.REQUEST, DispatcherType.FORWARD, DispatcherType.INCLUDE].each { type ->
            when(request.dispatcherType).thenReturn(type)
            audit.doGet(request, response)
            audit.doDelete(request, response)
            jobs.doGet(request, response)
            jobs.doPost(request, response)
            jobs.doDelete(request, response)
            save.doPost(request, response)
            download.doGet(request, response)
            services.doGet(request, response)
            post.doPost(request, response)
            replicate.doPost(request, response)
        }

        verify(response, times(30)).setStatus(403)
        verify(request, never()).getParameter(anyString())
        verify(request, never()).getRequestParameter(anyString())
        verifyNoInteractions(auditService)
    }

    @Test
    void jobsOnlyUserCanListJobsButCannotReadAudit() {
        def configuration = mock(ConfigurationService)
        def request = mock(SlingHttpServletRequest)
        def response = mock(SlingHttpServletResponse)
        def auditService = mock(AuditService)
        def jobManager = mock(JobManager)
        def jobs = new ScheduledJobsServlet()
        def audit = new AuditServlet()
        inject(jobs, "configurationService", configuration)
        inject(jobs, "auditService", auditService)
        inject(jobs, "jobManager", jobManager)
        inject(audit, "configurationService", configuration)
        def output = new StringWriter()
        when(response.writer).thenReturn(new PrintWriter(output))
        when(configuration.hasScheduledJobPermission(request)).thenReturn(true)

        jobs.doGet(request, response)
        audit.doGet(request, response)

        assertTrue(output.toString().contains('"data"'))
        verify(response).setStatus(403)
        verify(configuration).hasScheduledJobPermission(request)
        verify(configuration).hasPermission(request)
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
