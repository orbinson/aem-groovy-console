package be.orbinson.aem.groovy.console.audit

import be.orbinson.aem.groovy.console.response.RunScriptResponse
import org.apache.sling.api.SlingHttpServletRequest
import org.osgi.annotation.versioning.ProviderType

@ProviderType
interface AuditService {

    /**
     * Create an audit record for the given script execution response.
     *
     * @param response response containing execution result or exception
     */
    AuditRecord createAuditRecord(RunScriptResponse response)

    /**
     * Delete all audit records.
     *
     * @param userId user that owns the audit records
     */
    void deleteAllAuditRecords(String userId)

    /**
     * Delete an audit record.
     *
     * @param userId user that owns the audit record
     * @param relativePath relative path to audit record from parent audit resource
     */
    void deleteAuditRecord(String userId, String relativePath)

    /**
     * Get all audit records.
     *
     * @param userId user that owns the audit records
     * @return all audit records
     */
    List<AuditRecord> getAllAuditRecords(String userId)

    /**
     * Get all audit records for scheduled jobs.
     *
     * @return all audit records for scheduled jobs
     */
    List<AuditRecord> getAllScheduledJobAuditRecords()

    /**
     * Get the audit record for the given job ID.
     *
     * @param jobId Sling-generated ID for the job
     * @return audit record or null if not found
     */
    AuditRecord getAuditRecord(String jobId)

    /**
     * Get the audit record at the given relative path.
     *
     * @param userId user that owns the audit record
     * @param relativePath relative path to audit record from parent audit node
     * @return audit record or null if none exists
     */
    AuditRecord getAuditRecord(String userId, String relativePath)

    /**
     * Get a record only if the request has console permission and may access its owner.
     * Returns null if access is denied or the record does not exist.
     */
    AuditRecord getAuditRecord(SlingHttpServletRequest request, String userId, String relativePath)

    /**
     * Delete a record only if the request may access its owner.
     * Returns true if the record was deleted, false if access was denied or the record does not exist.
     */
    boolean deleteAuditRecord(SlingHttpServletRequest request, String userId, String relativePath)

    /**
     * Get a list of audit records for the given date range.
     *
     * @param userId user that owns the audit records
     * @param startDate start date
     * @param endDate end date
     * @return list of audit records in the given date range
     */
    List<AuditRecord> getAuditRecords(String userId, Calendar startDate, Calendar endDate)

    /**
     * Get a list of scheduled job audit records for the given date range.
     *
     * @param startDate start date
     * @param endDate end date
     * @return list of scheduled job audit records in the given date range
     */
    List<AuditRecord> getScheduledJobAuditRecords(Calendar startDate, Calendar endDate)
}
