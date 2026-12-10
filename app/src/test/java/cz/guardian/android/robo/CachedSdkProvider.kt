package cz.guardian.android.robo

import java.util.TreeMap
import javax.annotation.Priority
import javax.inject.Inject
import org.robolectric.internal.dependency.DependencyResolver
import org.robolectric.pluginapi.Sdk
import org.robolectric.plugins.DefaultSdkProvider

/**
 * Omezí Robolectric na Android ≤ 13 (API 33). Robolectric jinak vždy stahuje jádro
 * nejvyššího SDK (API 35), které v době psaní nebylo možné stáhnout (Maven Central HTTP 429).
 * Až bude jádro API 35 v cache, lze tento soubor i služební registraci smazat.
 */
@Priority(1)
class CachedSdkProvider @Inject constructor(resolver: DependencyResolver) : DefaultSdkProvider(resolver) {
    override fun populateSdks(knownSdks: TreeMap<Int, Sdk>) {
        super.populateSdks(knownSdks)
        knownSdks.keys.filter { it > 33 }.toList().forEach { knownSdks.remove(it) }
    }
}
