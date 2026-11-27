package de.volkrcraft.app

import android.app.Application
import org.xbill.DNS.config.AndroidResolverConfigProvider

/**
 * dnsjava cannot read /etc/resolv.conf on Android; with a context it asks the
 * ConnectivityManager for the active network's DNS servers instead. SRV lookups
 * need this before the first server address is resolved.
 */
class VolkrCraftApp : Application() {
    override fun onCreate() {
        super.onCreate()
        runCatching { AndroidResolverConfigProvider.setContext(this) }
    }
}
