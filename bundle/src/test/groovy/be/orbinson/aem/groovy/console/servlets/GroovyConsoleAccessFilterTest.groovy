package be.orbinson.aem.groovy.console.servlets

import be.orbinson.aem.groovy.console.configuration.ConfigurationService
import org.apache.sling.api.SlingHttpServletRequest
import org.apache.sling.api.SlingHttpServletResponse
import org.apache.sling.api.request.RequestPathInfo
import org.apache.sling.api.resource.ResourceResolver
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

import javax.servlet.DispatcherType
import javax.servlet.FilterChain

import static org.mockito.Mockito.*

class GroovyConsoleAccessFilterTest {

    private final GroovyConsoleAccessFilter filter = new GroovyConsoleAccessFilter()
    private final ConfigurationService configuration = mock(ConfigurationService)
    private final SlingHttpServletRequest request = mock(SlingHttpServletRequest)
    private final SlingHttpServletResponse response = mock(SlingHttpServletResponse)
    private final RequestPathInfo pathInfo = mock(RequestPathInfo)
    private final ResourceResolver resolver = [getUserID: { -> "anonymous" }] as ResourceResolver
    private final FilterChain chain = mock(FilterChain)

    @BeforeEach
    void setUp() {
        def field = GroovyConsoleAccessFilter.getDeclaredField("configurationService")
        field.accessible = true
        field.set(filter, configuration)
        when(request.requestPathInfo).thenReturn(pathInfo)
        when(request.resourceResolver).thenReturn(resolver)
    }

    @Test
    void deniesAnonymousConsolePaths() {
        ["/bin/groovyconsole", "/bin/groovyconsole.json", "/bin/groovyconsole/audit",
         "/bin/groovyconsole/services", "/bin/groovyconsole/jobs", "/bin/groovyconsole/jobs-extra"].each { path ->
            when(pathInfo.resourcePath).thenReturn(path)
            filter.doFilter(request, response, chain)
        }

        verify(response, times(6)).setStatus(403)
        verifyNoInteractions(chain)
    }

    @Test
    void deniesForwardAndInclude() {
        when(pathInfo.resourcePath).thenReturn("/bin/groovyconsole/audit")
        [DispatcherType.FORWARD, DispatcherType.INCLUDE].each { type ->
            when(request.dispatcherType).thenReturn(type)
            filter.doFilter(request, response, chain)
        }

        verify(response, times(2)).setStatus(403)
        verifyNoInteractions(chain)
    }

    @Test
    void allowsPermittedConsoleUser() {
        when(pathInfo.resourcePath).thenReturn("/bin/groovyconsole/audit")
        when(configuration.hasPermission(request)).thenReturn(true)

        filter.doFilter(request, response, chain)

        verify(chain).doFilter(request, response)
        verifyNoInteractions(response)
    }

    @Test
    void jobsPermissionDoesNotGrantConsolePermission() {
        when(configuration.hasScheduledJobPermission(request)).thenReturn(true)
        when(pathInfo.resourcePath).thenReturn("/bin/groovyconsole/jobs")
        filter.doFilter(request, response, chain)
        when(pathInfo.resourcePath).thenReturn("/bin/groovyconsole/audit")
        filter.doFilter(request, response, chain)

        verify(chain, times(1)).doFilter(request, response)
        verify(response).setStatus(403)
    }

    @Test
    void ignoresOtherPathsAndPrefixTricks() {
        ["/bin/groovyconsoleX", "/bin/groovyconsolejobs", "/bin/other", "/content/test"].each { path ->
            when(pathInfo.resourcePath).thenReturn(path)
            filter.doFilter(request, response, chain)
        }

        verify(chain, times(4)).doFilter(request, response)
        verifyNoInteractions(configuration, response)
    }
}
