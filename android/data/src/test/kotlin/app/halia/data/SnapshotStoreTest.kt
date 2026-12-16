package app.halia.data

import androidx.datastore.core.DataStoreFactory
import app.halia.data.settings.Settings
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class SnapshotStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "settings.json") }

    @Test
    fun `starts from the defaults when there is no file`() = runTest {
        val store = inProcess().store
        store.awaitLoaded()
        assertEquals(Settings(), store.value)
    }

    @Test
    fun `a change is visible at once, before it is written`() = runTest {
        val store = inProcess().store
        store.awaitLoaded()
        store.update { it.copy(userName = "Name") }
        assertEquals("Name", store.value.userName)
    }

    @Test
    fun `changes survive the process`() = runTest {
        val first = inProcess()
        first.store.awaitLoaded()
        first.store.update { it.copy(userName = "Name") }
        first.store.update { it.copy(dailyGoalMinutes = 45) }
        first.end()

        val second = inProcess().store
        second.awaitLoaded()
        assertEquals(Settings(userName = "Name", dailyGoalMinutes = 45), second.value)
    }

    @Test
    fun `changing nothing writes nothing`() = runTest {
        val process = inProcess()
        process.store.awaitLoaded()
        process.store.update { it.copy(userName = "") }
        process.end()
        assertFalse(file.exists())
    }

    @Test
    fun `reading before it is loaded is a bug, not a wrong answer`() = runTest {
        // Its scope never runs: the file is never read
        val store = SnapshotStore(dataStore(backgroundScope), Settings(), TestScope())
        assertFalse(store.isLoaded)
        assertThrows(IllegalStateException::class.java) { store.value }
        assertThrows(IllegalStateException::class.java) { store.update { it } }
    }

    @Test
    fun `an unreadable file does not stop Halia`() = runTest {
        // A folder where the file should be: every read and write fails
        assertTrue(file.mkdirs())
        val store = inProcess().store
        store.awaitLoaded()
        assertEquals(Settings(), store.value)
        store.update { it.copy(userName = "Name") }
        assertEquals("Name", store.value.userName)
    }

    private class Process(val store: SnapshotStore<Settings>, private val scope: CoroutineScope) {
        suspend fun end() = scope.coroutineContext.job.cancelAndJoin()
    }

    private fun TestScope.inProcess(): Process {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        return Process(SnapshotStore(dataStore(scope), Settings(), scope), scope)
    }

    private fun dataStore(scope: CoroutineScope) = DataStoreFactory.create(
        serializer = JsonSerializer(Settings.serializer(), Settings()),
        scope = scope,
        produceFile = { file }
    )
}
