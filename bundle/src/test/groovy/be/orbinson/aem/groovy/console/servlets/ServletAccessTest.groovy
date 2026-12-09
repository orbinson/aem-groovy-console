package be.orbinson.aem.groovy.console.servlets

import be.orbinson.aem.groovy.console.audit.AuditService
import be.orbinson.aem.groovy.console.configuration.ConfigurationService
import org.apache.sling.api.SlingHttpServletRequest
import be.orbinson.aem.groovy.console.constants.GroovyConsoleConstants
import org.apache.sling.api.SlingHttpServletResponse
import org.apache.sling.api.resource.ResourceResolver
import org.apache.sling.event.jobs.JobManager
import org.apache.sling.event.jobs.ScheduledJobInfo
import org.junit.jupiter.api.Test

import javax.servlet.DispatcherType

import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertFalse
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
        def services = new ServicesListServlet()
        def post = new ScriptPostServlet()
        def replicate = new ReplicateScriptServlet()

        [audit, jobs, save, services, post, replicate].each { servlet ->
            inject(servlet, "configurationService", configuration)
        }
        inject(audit, "auditService", auditService)

        [DispatcherType.REQUEST, DispatcherType.FORWARD, DispatcherType.INCLUDE].each { type ->
            when(request.dispatcherType).thenReturn(type)
            audit.doGet(request, response)
            audit.doDelete(request, response)
            jobs.doGet(request, response)
            jobs.doPost(request, response)
            jobs.doDelete(request, response)
            save.doPost(request, response)
            services.doGet(request, response)
            post.doPost(request, response)
            replicate.doPost(request, response)
        }

        verify(response, times(27)).setStatus(403)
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
        def scheduledJob = mock(ScheduledJobInfo)
        when(scheduledJob.jobProperties).thenReturn([script: "println 1"] as Map<String, Object>)
        when(scheduledJob.nextScheduledExecution).thenReturn(new Date())
        when(jobManager.getScheduledJobs(anyString(), anyLong(), any())).thenReturn([scheduledJob])
        when(auditService.allScheduledJobAuditRecords).thenReturn([])

        jobs.doGet(request, response)
        audit.doGet(request, response)

        assertTrue(output.toString().contains('"data"'))
        assertTrue(output.toString().contains('"downloadUrl":""'), output.toString())
        verify(response).setStatus(403)
        verify(configuration).hasScheduledJobPermission(request)
        verify(configuration, times(2)).hasPermission(request)
        verify(auditService, never()).allScheduledJobAuditRecords
    }

    @Test
    void auditListShowsScheduledJobRecordsOnceAndOnlyWithScheduledJobPermission() {
        def configuration = mock(ConfigurationService)
        def request = mock(SlingHttpServletRequest)
        def response = mock(SlingHttpServletResponse)
        def auditService = mock(AuditService)
        def audit = new AuditServlet()
        inject(audit, "configurationService", configuration)
        inject(audit, "auditService", auditService)
        when(configuration.hasPermission(request)).thenReturn(true)
        when(configuration.displayAllAuditRecords).thenReturn(true)
        when(request.resourceResolver).thenReturn([getUserID: { -> "alice" }] as ResourceResolver)
        def own = auditRecord("alice")
        def scheduled = auditRecord(GroovyConsoleConstants.SYSTEM_USER_NAME)
        when(auditService.getAllAuditRecords("alice")).thenReturn([own])
        when(auditService.allScheduledJobAuditRecords).thenReturn([scheduled])

        def withoutPermission = new StringWriter()
        when(response.writer).thenReturn(new PrintWriter(withoutPermission))
        audit.doGet(request, response)

        when(configuration.hasScheduledJobPermission(request)).thenReturn(true)
        def withPermission = new StringWriter()
        when(response.writer).thenReturn(new PrintWriter(withPermission))
        audit.doGet(request, response)

        assertFalse(withoutPermission.toString().contains(GroovyConsoleConstants.SYSTEM_USER_NAME))
        assertEquals(1, withPermission.toString().count(GroovyConsoleConstants.SYSTEM_USER_NAME + "\""))
    }

    private static auditRecord(String userId) {
        new Expando(userId: userId, date: Calendar.instance, script: "script", jobProperties: [:], relativePath: "2026/12/07/record")
    }

    @Test
    void anonymousDownloadAndRecordLookupsGetNotFound() {
        def configuration = mock(ConfigurationService)
        def request = mock(SlingHttpServletRequest)
        def response = mock(SlingHttpServletResponse)
        def auditService = mock(AuditService)
        def download = new ScriptDownloadServlet()
        def audit = new AuditServlet()
        inject(download, "auditService", auditService)
        inject(audit, "auditService", auditService)
        inject(audit, "configurationService", configuration)
        when(request.getParameter("userId")).thenReturn("someone-else")
        when(request.getParameter("script")).thenReturn("2026/12/07/record")

        download.doGet(request, response)
        audit.doGet(request, response)
        audit.doDelete(request, response)

        verify(auditService, times(2)).getAuditRecord(request, "someone-else", "2026/12/07/record")
        verify(auditService).deleteAuditRecord(request, "someone-else", "2026/12/07/record")
        verify(response, times(3)).setStatus(404)
        verifyNoInteractions(configuration)
    }

    private static void inject(Object target, String name, Object value) {
        def field = target.class.getDeclaredField(name)
        field.accessible = true
        field.set(target, value)
    }
}
