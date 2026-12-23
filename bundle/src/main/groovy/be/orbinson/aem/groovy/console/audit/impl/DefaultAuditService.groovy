package be.orbinson.aem.groovy.console.audit.impl

import be.orbinson.aem.groovy.console.audit.AuditRecord
import be.orbinson.aem.groovy.console.audit.AuditService
import be.orbinson.aem.groovy.console.configuration.ConfigurationService
import be.orbinson.aem.groovy.console.constants.GroovyConsoleConstants
import be.orbinson.aem.groovy.console.response.RunScriptResponse
import org.apache.sling.api.SlingHttpServletRequest
import groovy.transform.Synchronized
import groovy.util.logging.Slf4j
import org.apache.jackrabbit.JcrConstants
import org.apache.jackrabbit.oak.spi.nodetype.NodeTypeConstants
import org.apache.sling.api.resource.*
import org.apache.sling.jcr.resource.api.JcrResourceConstants
import org.osgi.service.component.annotations.Component
import org.osgi.service.component.annotations.Reference

import static be.orbinson.aem.groovy.console.constants.GroovyConsoleConstants.*

@Component(service = AuditService, immediate = true)
@Slf4j("LOG")
class DefaultAuditService implements AuditService {

    private static final String DATE_FORMAT_YEAR = "yyyy"

    private static final String DATE_FORMAT_MONTH = "MM"

    private static final String DATE_FORMAT_DAY = "dd"

    @Reference
    private ResourceResolverFactory resourceResolverFactory

    @Reference
    private ConfigurationService configurationService

    @Override
    AuditRecord createAuditRecord(RunScriptResponse response) {
        def auditRecord

        withResourceResolver { ResourceResolver resourceResolver ->
            try {
                def auditRecordResource = addAuditRecordResource(resourceResolver, response.userId)

                setAuditRecordResourceProperties(resourceResolver, auditRecordResource, response)

                auditRecord = new AuditRecord(auditRecordResource)

                LOG.debug("created audit record : {}", auditRecord)

                auditRecord
            } catch (PersistenceException e) {
                LOG.error("error creating audit record", e)

                throw e
            }
        }
    }

    @Override
    void deleteAllAuditRecords(String userId) {
        withResourceResolver { ResourceResolver resourceResolver ->
            try {
                // never widened by display-all: callers only clear their own records
                def auditNodePath = "$AUDIT_PATH/$userId".toString()
                def auditResource = resourceResolver.getResource(auditNodePath)

                if (auditResource) {
                    auditResource.listChildren().each { resource ->
                        resourceResolver.delete(resource)
                    }

                    LOG.debug("deleted all audit record resources for path : {}", auditNodePath)

                    resourceResolver.commit()
                } else {
                    LOG.debug("audit resource not found for user ID : {}", userId)
                }
            } catch (PersistenceException e) {
                LOG.error("error deleting audit records", e)

                throw e
            }
        }
    }

    @Override
    void deleteAuditRecord(String userId, String relativePath) {
        deleteAuditRecordIfExists(userId, relativePath)
    }

    private boolean deleteAuditRecordIfExists(String userId, String relativePath) {
        withResourceResolver { ResourceResolver resourceResolver ->
            try {
                def auditRecordResource = resourceResolver.getResource("$AUDIT_PATH/$userId/$relativePath")

                if (auditRecordResource) {
                    resourceResolver.delete(auditRecordResource)

                    LOG.debug("deleted audit record for user : {} at relative path : {}", userId, relativePath)

                    resourceResolver.commit()

                    true
                } else {
                    LOG.debug("audit record not found for user : {} at relative path : {}", userId, relativePath)

                    false
                }
            } catch (PersistenceException e) {
                LOG.error("error deleting audit record", e)

                throw e
            }
        }
    }

    @Override
    List<AuditRecord> getAllAuditRecords(String userId) {
        withResourceResolver { ResourceResolver resourceResolver ->
            if (configurationService.displayAllAuditRecords) {
                // scheduled job records are only listed through getAllScheduledJobAuditRecords
                def auditResource = resourceResolver.getResource(AUDIT_PATH)

                auditResource ? auditResource.children.findAll { it.name != GroovyConsoleConstants.SYSTEM_USER_NAME }
                        .collectMany { findAllAuditRecords(resourceResolver, it.path) } : []
            } else {
                findAllAuditRecords(resourceResolver, "$AUDIT_PATH/$userId")
            }
        }
    }

    @Override
    List<AuditRecord> getAllScheduledJobAuditRecords() {
        withResourceResolver { ResourceResolver resourceResolver ->
            findAllAuditRecords(resourceResolver, "$AUDIT_PATH/${GroovyConsoleConstants.SYSTEM_USER_NAME}")
        }
    }

    @Override
    AuditRecord getAuditRecord(String jobId) {
        withResourceResolver { ResourceResolver resourceResolver ->
            findAllAuditRecords(resourceResolver, AUDIT_PATH).find { auditRecord ->
                auditRecord.jobId == jobId
            }
        }
    }

    @Override
    AuditRecord getAuditRecord(String userId, String relativePath) {
        def auditRecord = null

        withResourceResolver { ResourceResolver resourceResolver ->
            def auditRecordResource = resourceResolver.getResource("$AUDIT_PATH/$userId/$relativePath")

            if (auditRecordResource) {
                auditRecord = new AuditRecord(auditRecordResource)

                LOG.debug("found audit record : {}", auditRecord)
            }
        }

        auditRecord
    }

    @Override
    AuditRecord getAuditRecord(SlingHttpServletRequest request, String userId, String relativePath) {
        canReadAuditRecord(request, userId, relativePath) ? getAuditRecord(userId, relativePath) : null
    }

    @Override
    boolean deleteAuditRecord(SlingHttpServletRequest request, String userId, String relativePath) {
        canDeleteAuditRecord(request, userId, relativePath) && deleteAuditRecordIfExists(userId, relativePath)
    }

    private boolean canReadAuditRecord(SlingHttpServletRequest request, String userId, String relativePath) {
        if (canAccessRecordLocation(request, userId, relativePath)) {
            if (userId == request.resourceResolver.userID) {
                return true
            }
            if (userId == GroovyConsoleConstants.SYSTEM_USER_NAME) {
                return configurationService.hasScheduledJobPermission(request)
            }
            return configurationService.displayAllAuditRecords
        }

        false
    }

    // deleting is never widened by the display-all setting: own records, or scheduled job records for job managers
    private boolean canDeleteAuditRecord(SlingHttpServletRequest request, String userId, String relativePath) {
        if (canAccessRecordLocation(request, userId, relativePath)) {
            if (userId == request.resourceResolver.userID) {
                return true
            }
            return userId == GroovyConsoleConstants.SYSTEM_USER_NAME && configurationService.hasScheduledJobPermission(request)
        }

        false
    }

    private boolean canAccessRecordLocation(SlingHttpServletRequest request, String userId, String relativePath) {
        configurationService.hasPermission(request) && isInsideUserAuditFolder(userId, relativePath)
    }

    private static boolean isInsideUserAuditFolder(String userId, String relativePath) {
        if (userId && relativePath) {
            def userRoot = "$AUDIT_PATH/$userId".toString()
            def recordPath = ResourceUtil.normalize("$userRoot/$relativePath")

            // the user folder must be a direct child of the audit root, so a userId with a slash is rejected
            return ResourceUtil.normalize(userRoot) == userRoot && ResourceUtil.getParent(userRoot) == AUDIT_PATH &&
                    recordPath?.startsWith("$userRoot/")
        }

        false
    }

    @Override
    List<AuditRecord> getAuditRecords(String userId, Calendar startDate, Calendar endDate) {
        getAuditRecordsForDateRange(getAllAuditRecords(userId), startDate, endDate)
    }

    @Override
    List<AuditRecord> getScheduledJobAuditRecords(Calendar startDate, Calendar endDate) {
        getAuditRecordsForDateRange(allScheduledJobAuditRecords, startDate, endDate)
    }

    @Synchronized
    private Resource addAuditRecordResource(ResourceResolver resourceResolver, String userId) {
        def date = Calendar.instance
        def year = date.format(DATE_FORMAT_YEAR)
        def month = date.format(DATE_FORMAT_MONTH)
        def day = date.format(DATE_FORMAT_DAY)

        def auditRecordFolderResource = ResourceUtil.getOrCreateResource(resourceResolver, "$AUDIT_PATH/$userId/$year/$month/$day",
                JcrResourceConstants.NT_SLING_FOLDER, JcrResourceConstants.NT_SLING_FOLDER, true)

        def auditRecordName = ResourceUtil.createUniqueChildName(auditRecordFolderResource, "record")

        def props = [
                (JcrConstants.JCR_MIXINTYPES): NodeTypeConstants.MIX_CREATED,
                (JcrConstants.JCR_CREATED)   : Calendar.getInstance()
        ]
        def auditRecordResource = ResourceUtil.getOrCreateResource(resourceResolver, auditRecordFolderResource.getPath() + "/" + auditRecordName,
                props, JcrResourceConstants.NT_SLING_FOLDER, true)

        auditRecordResource
    }

    private static void setAuditRecordResourceProperties(ResourceResolver resourceResolver, Resource auditRecordResource, RunScriptResponse response) {
        def valueMap = auditRecordResource.adaptTo(ModifiableValueMap.class);
        valueMap.put(SCRIPT, response.script)

        if (response.data) {
            valueMap.put(DATA, response.data)
        }

        if (response.jobId) {
            valueMap.put(JOB_ID, response.jobId)
        }

        if (response.jobProperties) {
            response.jobProperties.toMap()
                    .findAll { entry -> AUDIT_JOB_PROPERTIES.contains(entry.key) }
                    .each { entry ->
                        if (entry.value instanceof String) {
                            valueMap.put(entry.key, entry.value as String)
                        } else if (entry.value instanceof Calendar) {
                            valueMap.put(entry.key, entry.value as Calendar)
                        }
                    }
        }

        if (response.exceptionStackTrace) {
            valueMap.put(EXCEPTION_STACK_TRACE, response.exceptionStackTrace)

            if (response.output) {
                valueMap.put(OUTPUT, response.output)
            }
        } else {
            if (response.result) {
                valueMap.put(RESULT, response.result)
            }

            if (response.output) {
                valueMap.put(OUTPUT, response.output)
            }

            valueMap.put(RUNNING_TIME, response.runningTime)
        }

        resourceResolver.commit()
    }

    private List<AuditRecord> findAllAuditRecords(ResourceResolver resourceResolver, String auditNodePath) {
        def auditRecords = []

        def auditResource = resourceResolver.getResource(auditNodePath)

        if (auditResource) {
            auditResource.listChildren().each { resource ->
                if (resource.name.startsWith(AUDIT_RECORD_NODE_PREFIX)) {
                    auditRecords.add(new AuditRecord(resource))
                }

                auditRecords.addAll(findAllAuditRecords(resourceResolver, resource.path))
            }
        }

        auditRecords
    }

    private static List<AuditRecord> getAuditRecordsForDateRange(List<AuditRecord> auditRecords, Calendar startDate, Calendar endDate) {
        auditRecords.findAll { auditRecord ->
            // compare on a copy so the record's own timestamp keeps its time-of-day for later display
            def auditRecordDate = auditRecord.date.clone() as Calendar

            auditRecordDate.set(Calendar.HOUR_OF_DAY, 0)
            auditRecordDate.set(Calendar.MINUTE, 0)
            auditRecordDate.set(Calendar.SECOND, 0)
            auditRecordDate.set(Calendar.MILLISECOND, 0)

            !auditRecordDate.before(startDate) && !auditRecordDate.after(endDate)
        }
    }

    private <T> T withResourceResolver(Closure<T> closure) {
        resourceResolverFactory.getServiceResourceResolver(null).withCloseable(closure)
    }
}
