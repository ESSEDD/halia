package app.halia

import android.app.backup.BackupAgent
import android.content.Context
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter

/**
 * What Android would copy, according to its own parser of the rules: nothing to the cloud, the
 * settings and the history to a new phone.
 */
@RunWith(RobolectricTestRunner::class)
class BackupRulesTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    /** The default storage, at the path Robolectric gives it when asked for by name. */
    private val storage = call<Context>(context, "createCredentialProtectedStorageContext")

    /** Everything Halia stores, and something in every other place it could use. */
    private val stored = listOf(
        storage.filesDir.resolve("datastore/settings.json"),
        storage.getDatabasePath("history.db"),
        storage.getDatabasePath("history.db-wal"),
        storage.filesDir.resolve("datastore/sessions.json"),
        storage.filesDir.resolve("anything"),
        storage.dataDir.resolve("shared_prefs/anything.xml"),
        storage.dataDir.resolve("anything"),
        checkNotNull(context.getExternalFilesDir(null)).resolve("anything"),
        context.createDeviceProtectedStorageContext().filesDir.resolve("anything")
    ).map { it.canonicalFile }
    private val transferred = stored.take(3)

    /** Robolectric does not read these attributes of the manifest. */
    private fun useRules(dataExtraction: Int) {
        val app = context.applicationInfo
        ReflectionHelpers.setField(app, "dataExtractionRulesRes", dataExtraction)
        ReflectionHelpers.setField(app, "fullBackupContent", R.xml.backup_rules)
    }

    @Before
    fun useCurrentRules() = useRules(R.xml.data_extraction_rules)

    @Test
    fun `nothing is copied to the cloud`() {
        assertEquals(emptyList<File>(), copied(CLOUD))
    }

    @Test
    fun `a new phone gets the settings and the history, not the running sessions`() {
        assertEquals(transferred, copied(DEVICE_TRANSFER))
    }

    @Test
    fun `before Android 12 the same files need a direct transfer`() {
        useRules(dataExtraction = 0)
        assertEquals(emptyList<File>(), copied(CLOUD, transportFlags = 0))
        assertEquals(
            emptyList<File>(),
            copied(CLOUD, BackupAgent.FLAG_CLIENT_SIDE_ENCRYPTION_ENABLED)
        )
        assertEquals(transferred, copied(CLOUD, BackupAgent.FLAG_DEVICE_TO_DEVICE_TRANSFER))
    }

    /** The [stored] files that [BackupAgent] would copy: it applies the parsed rules like this. */
    private fun copied(destination: Int, transportFlags: Int = 0): List<File> {
        val scheme = ReflectionHelpers.callConstructor(
            Class.forName("android.app.backup.FullBackup\$BackupScheme"),
            ClassParameter.from(Context::class.java, context),
            ClassParameter.from(Int::class.java, destination)
        )
        val includes = call<Map<String, Set<Any>>>(scheme, "maybeParseAndGetCanonicalIncludePaths")
            .values.flatten()
        val excludes = call<Set<Any>>(scheme, "maybeParseAndGetCanonicalExcludePaths")
        return stored.filter { file ->
            val included = includes.isEmpty() ||
                includes.any {
                    val flags = call<Int>(it, "getRequiredFlags")
                    file.startsWith(path(it)) && transportFlags and flags == flags
                }
            included && excludes.none { file.startsWith(path(it)) }
        }
    }

    private fun path(rule: Any) = File(call<String>(rule, "getPath"))

    private fun <T> call(target: Any, method: String): T =
        ReflectionHelpers.callInstanceMethod(target, method)

    private companion object {
        /** `BackupAnnotations.BackupDestination` */
        const val CLOUD = 0
        const val DEVICE_TRANSFER = 1
    }
}
