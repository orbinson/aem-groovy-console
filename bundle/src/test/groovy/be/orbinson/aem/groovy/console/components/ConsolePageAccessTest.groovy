package be.orbinson.aem.groovy.console.components

import be.orbinson.aem.groovy.console.GroovyConsoleService
import be.orbinson.aem.groovy.console.api.ActiveJob
import be.orbinson.aem.groovy.console.configuration.ConfigurationService
import groovy.json.JsonSlurper
import org.apache.sling.api.SlingHttpServletRequest
import org.apache.sling.api.SlingHttpServletResponse
import org.apache.sling.event.jobs.Job
import org.junit.jupiter.api.Test

import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertFalse
import static org.junit.jupiter.api.Assertions.assertTrue
import static org.mockito.ArgumentMatchers.anyInt
import static org.mockito.Mockito.*

class ConsolePageAccessTest {

    private final ConfigurationService configuration = mock(ConfigurationService)
    private final SlingHttpServletRequest request = mock(SlingHttpServletRequest)
    private final SlingHttpServletResponse response = mock(SlingHttpServletResponse)

    @Test
    void userWithoutAnyPermissionIsForbidden() {
        assertFalse(access().allowed)
        verify(response).setStatus(403)
    }

    @Test
    void consolePermissionGrantsAccess() {
        when(configuration.hasPermission(request)).thenReturn(true)

        assertTrue(access().allowed)
        verify(response, never()).setStatus(anyInt())
    }

    @Test
    void scheduledJobPermissionGrantsAccess() {
        when(configuration.hasScheduledJobPermission(request)).thenReturn(true)

        assertTrue(access().allowed)
        verify(response, never()).setStatus(anyInt())
    }

    @Test
    void activeJobsRequireScheduledJobPermission() {
        def consoleService = mock(GroovyConsoleService)
        when(consoleService.activeJobs).thenReturn([new ActiveJob(mock(Job))])
        when(configuration.hasPermission(request)).thenReturn(true)
        def services = [configurationService: configuration, groovyConsoleService: consoleService, request: request]
        def body = inject(new Body(), services)
        def panel = inject(new ActiveJobsPanel(), services)

        assertFalse(body.hasActiveJobs)
        assertTrue(panel.activeJobs.empty)

        when(configuration.hasScheduledJobPermission(request)).thenReturn(true)

        assertTrue(body.hasActiveJobs)
        assertFalse(panel.activeJobs.empty)
    }

    @Test
    void modernConfigListsActiveJobsOnlyWithScheduledJobPermission() {
        def job = mock(Job)
        when(job.id).thenReturn("job-1")
        when(job.processingStarted).thenReturn(Calendar.instance)
        when(job.propertyNames).thenReturn(["script", "jobTitle"] as Set)
        when(job.getProperty("script")).thenReturn("println 1")
        when(job.getProperty("jobTitle")).thenReturn("secret job")
        def consoleService = mock(GroovyConsoleService)
        when(consoleService.activeJobs).thenReturn([new ActiveJob(job)])
        when(configuration.hasPermission(request)).thenReturn(true)
        def config = inject(new ModernConsoleConfig(), [configurationService: configuration,
                                                        groovyConsoleService: consoleService, request: request])

        assertEquals([], new JsonSlurper().parseText(config.json).activeJobs)

        when(configuration.hasScheduledJobPermission(request)).thenReturn(true)

        assertEquals(["job-1"], new JsonSlurper().parseText(config.json).activeJobs*.id)
    }

    private ConsoleAccess access() {
        def access = inject(new ConsoleAccess(), [configurationService: configuration, request: request, response: response])
        access.init()
        access
    }

    private static <T> T inject(T target, Map<String, Object> values) {
        values.each { name, value ->
            def field = target.class.getDeclaredField(name)
            field.accessible = true
            field.set(target, value)
        }
        target
    }
}
