package be.orbinson.aem.groovy.console.streaming.impl

import be.orbinson.aem.groovy.console.GroovyConsoleService
import be.orbinson.aem.groovy.console.api.context.ScriptContext
import be.orbinson.aem.groovy.console.response.RunScriptResponse
import be.orbinson.aem.groovy.console.streaming.ExecutionCallback
import be.orbinson.aem.groovy.console.streaming.ExecutionRegistry
import groovy.util.logging.Slf4j
import org.osgi.service.component.annotations.Activate
import org.osgi.service.component.annotations.Component
import org.osgi.service.component.annotations.Deactivate
import org.osgi.service.component.annotations.Reference

import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

@Component(service = ExecutionRegistry, immediate = true)
@Slf4j("LOG")
class DefaultExecutionRegistry implements ExecutionRegistry {

    /** Completed executions are kept available for polling for this long. */
    private static final long RETENTION_MILLIS = TimeUnit.MINUTES.toMillis(10)

    @Reference
    private GroovyConsoleService groovyConsoleService

    /** Static: OSGi startup churn can leave the run and stream servlets holding different instances of this service. */
    private static final Map<String, Execution> EXECUTIONS = new ConcurrentHashMap<>()

    private volatile ExecutorService executor

    /** Private monitor, so callers cannot block executor() by locking the service itself. */
    private final Object executorLock = new Object()

    @Activate
    void activate() {
        executor = Executors.newCachedThreadPool()
    }

    @Deactivate
    void deactivate() {
        executor?.shutdownNow()
    }

    private ExecutorService executor() {
        synchronized (executorLock) {
            if (executor == null || executor.shutdown) {
                executor = Executors.newCachedThreadPool()
            }

            return executor
        }
    }

    @Override
    String start(ScriptContext scriptContext) {
        start(scriptContext, null)
    }

    @Override
    String start(ScriptContext scriptContext, ExecutionCallback callback) {
        evictExpired()

        def executionId = UUID.randomUUID().toString()
        def execution = new Execution(scriptContext: scriptContext)

        EXECUTIONS[executionId] = execution

        executor().submit {
            def start = System.currentTimeMillis()

            try {
                def response = groovyConsoleService.runScript(scriptContext)
                execution.response = response

                if (callback != null) {
                    // run post-processing while the resolver is still open
                    callback.onComplete(response, System.currentTimeMillis() - start)
                }
            } catch (Throwable t) {
                LOG.error("error running async script execution : {}", executionId, t)
            } finally {
                // finishedAt first: readers key off done, and must not see it unset
                execution.finishedAt.set(System.currentTimeMillis())
                execution.done = true

                try {
                    scriptContext.resourceResolver.close()
                } catch (Throwable ignored) {
                    // resolver already closed
                }
            }
        }

        LOG.debug("started async script execution : {}", executionId)

        executionId
    }

    @Override
    Map<String, Object> poll(String executionId, int offset) {
        def execution = EXECUTIONS[executionId]

        if (!execution) {
            return null
        }

        def output = execution.scriptContext.outputStream.toString(StandardCharsets.UTF_8.name())
        def safeOffset = Math.min(Math.max(offset, 0), output.length())

        def result = [
                chunk : output.substring(safeOffset),
                offset: output.length(),
                done  : execution.done
        ] as Map<String, Object>

        if (execution.done) {
            result.response = execution.response
        }

        result
    }

    private void evictExpired() {
        def now = System.currentTimeMillis()

        EXECUTIONS.entrySet().removeAll { entry ->
            def execution = entry.value
            def finishedAt = execution.finishedAt.get()

            execution.done && finishedAt && (now - finishedAt) > RETENTION_MILLIS
        }
    }

    private static class Execution {

        ScriptContext scriptContext

        volatile RunScriptResponse response

        volatile boolean done

        /** 0 until the execution finishes. Atomic rather than a volatile primitive, which
         *  sonar groovydre:S9373 flags as non-atomic on 32-bit JVMs. */
        final AtomicLong finishedAt = new AtomicLong()
    }
}
