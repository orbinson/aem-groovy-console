package be.orbinson.aem.groovy.console.servlets

import be.orbinson.aem.groovy.console.configuration.ConfigurationService
import groovy.util.logging.Slf4j
import org.apache.sling.api.SlingHttpServletRequest
import org.apache.sling.api.SlingHttpServletResponse
import org.apache.sling.servlets.annotations.SlingServletFilter
import org.apache.sling.servlets.annotations.SlingServletFilterScope
import org.osgi.service.component.annotations.Component
import org.osgi.service.component.annotations.Reference

import javax.servlet.Filter
import javax.servlet.FilterChain
import javax.servlet.FilterConfig
import javax.servlet.ServletException
import javax.servlet.ServletRequest
import javax.servlet.ServletResponse

import static javax.servlet.http.HttpServletResponse.SC_FORBIDDEN

@Component(service = Filter, property = ["service.ranking:Integer=2147483647"])
@SlingServletFilter(scope = [SlingServletFilterScope.REQUEST, SlingServletFilterScope.FORWARD, SlingServletFilterScope.INCLUDE])
@Slf4j("LOG")
class GroovyConsoleAccessFilter implements Filter {

    private static final String ROOT = "/bin/groovyconsole"

    @Reference
    private ConfigurationService configurationService

    @Override
    void init(FilterConfig filterConfig) {}

    @Override
    void destroy() {}

    @Override
    void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
        if (!(request instanceof SlingHttpServletRequest) || !(response instanceof SlingHttpServletResponse)) {
            throw new ServletException("Expected a Sling request and response")
        }

        def slingRequest = request as SlingHttpServletRequest
        def path = slingRequest.requestPathInfo.resourcePath
        if (path == ROOT || path.startsWith(ROOT + "/") || path.startsWith(ROOT + ".")) {
            def allowed = path.startsWith(ROOT + "/jobs") ?
                    configurationService.hasScheduledJobPermission(slingRequest) :
                    configurationService.hasPermission(slingRequest)

            if (!allowed) {
                LOG.warn("Groovy Console access denied for path {} and userId {}", path, slingRequest.resourceResolver.userID)
                (response as SlingHttpServletResponse).status = SC_FORBIDDEN
                return
            }
        }

        chain.doFilter(request, response)
    }
}
