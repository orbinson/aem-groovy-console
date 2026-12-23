package be.orbinson.aem.groovy.console.components

import be.orbinson.aem.groovy.console.configuration.ConfigurationService
import org.apache.sling.api.SlingHttpServletRequest
import org.apache.sling.api.SlingHttpServletResponse
import org.apache.sling.models.annotations.Model
import org.apache.sling.models.annotations.injectorspecific.OSGiService
import org.apache.sling.models.annotations.injectorspecific.Self
import org.apache.sling.models.annotations.injectorspecific.SlingObject

import javax.annotation.PostConstruct

import static javax.servlet.http.HttpServletResponse.SC_FORBIDDEN

/**
 * Decides whether the console page is served: users need the console or the scheduled-job permission.
 */
@Model(adaptables = SlingHttpServletRequest)
class ConsoleAccess {

    @OSGiService
    private ConfigurationService configurationService

    @Self
    private SlingHttpServletRequest request

    @SlingObject
    private SlingHttpServletResponse response

    private boolean allowed

    @PostConstruct
    void init() {
        allowed = configurationService.hasPermission(request) || configurationService.hasScheduledJobPermission(request)

        if (!allowed) {
            response.status = SC_FORBIDDEN
        }
    }

    boolean isAllowed() {
        allowed
    }
}
