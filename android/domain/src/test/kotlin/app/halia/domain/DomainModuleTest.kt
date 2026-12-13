package app.halia.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DomainModuleTest {
    @Test
    fun `module is wired and runs JVM tests`() {
        assertEquals("domain", DomainModule.NAME)
    }
}
