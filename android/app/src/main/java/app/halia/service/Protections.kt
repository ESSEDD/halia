package app.halia.service

import app.halia.AppTargets
import app.halia.SupervisedApps
import app.halia.data.HaliaData
import app.halia.data.settings.AppSettings
import app.halia.domain.quota.VideoQuota
import javax.inject.Inject

/** What the user chose for an app, by the name of its package on this phone. */
class Protections @Inject constructor(
    private val data: HaliaData,
    private val supervised: SupervisedApps
) {

    fun of(pkg: String): AppSettings = data.settings.value.app(AppTargets.canonicalKey(pkg))

    fun hasPause(pkg: String): Boolean = pkg in supervised && of(pkg).pause

    /** Videos until the next stop in this session; 0 is no limit. */
    fun quota(pkg: String): Int = VideoQuota.effective(
        of(pkg).videosPerSession,
        data.sessions.extraQuota(AppTargets.canonicalKey(pkg))
    )
}
