package app.halia.service

import android.accessibilityservice.AccessibilityService
import android.app.Service
import app.halia.SupervisedApps
import app.halia.domain.foreground.ForegroundTracker
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ServiceComponent
import dagger.hilt.android.scopes.ServiceScoped

/** What the parts of the accessibility service share. Halia has no other service. */
@Module
@InstallIn(ServiceComponent::class)
object ServiceModule {

    @Provides
    fun accessibilityService(service: Service) = service as AccessibilityService

    @Provides
    @ServiceScoped
    fun foregroundTracker(service: Service, supervised: SupervisedApps) =
        ForegroundTracker(service.packageName) { it in supervised }
}
