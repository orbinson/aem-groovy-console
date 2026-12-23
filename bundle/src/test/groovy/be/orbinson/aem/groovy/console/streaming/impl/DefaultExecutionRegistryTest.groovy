package be.orbinson.aem.groovy.console.streaming.impl

import be.orbinson.aem.groovy.console.GroovyConsoleService
import be.orbinson.aem.groovy.console.api.context.ScriptContext
import org.apache.sling.api.resource.ResourceResolver
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertNotNull
import static org.junit.jupiter.api.Assertions.assertNull
import static org.mockito.Mockito.mock
import static org.mockito.Mockito.when

class DefaultExecutionRegistryTest {

    private final DefaultExecutionRegistry stale = createRegistry()

    private final DefaultExecutionRegistry current = createRegistry()

    @BeforeEach
    void activate() {
        stale.activate()
        current.activate()
    }

    @AfterEach
    void deactivate() {
        stale.deactivate()
        current.deactivate()
    }

    @Test
    void executionStartedOnStaleInstanceCanBePolledOnCurrentInstance() {
        stale.deactivate()

        def executionId = stale.start(createScriptContext("output"))

        def result = current.poll(executionId, 0)

        assertNotNull(result)
        assertEquals("output", result.chunk)
    }

    @Test
    void deactivatingStaleInstanceKeepsExecutionsOfCurrentInstance() {
        def executionId = current.start(createScriptContext("output"))

        stale.deactivate()

        assertNotNull(current.poll(executionId, 0))
    }

    @Test
    void unknownExecutionIsNotFound() {
        assertNull(current.poll("unknown", 0))
    }

    private static DefaultExecutionRegistry createRegistry() {
        def registry = new DefaultExecutionRegistry()
        def field = DefaultExecutionRegistry.getDeclaredField("groovyConsoleService")
        field.accessible = true
        field.set(registry, mock(GroovyConsoleService))
        registry
    }

    private static ScriptContext createScriptContext(String output) {
        def outputStream = new ByteArrayOutputStream()
        outputStream.write(output.bytes)

        def scriptContext = mock(ScriptContext)
        when(scriptContext.outputStream).thenReturn(outputStream)
        when(scriptContext.resourceResolver).thenReturn(mock(ResourceResolver))
        scriptContext
    }
}
