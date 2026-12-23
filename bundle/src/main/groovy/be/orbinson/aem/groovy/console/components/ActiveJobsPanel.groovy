package be.orbinson.aem.groovy.console.components


import be.orbinson.aem.groovy.console.GroovyConsoleService
import be.orbinson.aem.groovy.console.api.ActiveJob
import be.orbinson.aem.groovy.console.configuration.ConfigurationService
import org.apache.sling.api.SlingHttpServletRequest
import org.apache.sling.models.annotations.Model
import org.apache.sling.models.annotations.injectorspecific.OSGiService
import org.apache.sling.models.annotations.injectorspecific.Self

@Model(adaptables = SlingHttpServletRequest)
class ActiveJobsPanel {

    @OSGiService
    private GroovyConsoleService groovyConsoleService

    @OSGiService
    private ConfigurationService configurationService

    @Self
    private SlingHttpServletRequest request

    List<ActiveJob> getActiveJobs() {
        // checked here as well: the panel script can be requested directly through a selector
        configurationService.hasScheduledJobPermission(request) ? groovyConsoleService.activeJobs : []
    }
}
