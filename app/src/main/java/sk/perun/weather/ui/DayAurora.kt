package sk.perun.weather.ui

import java.time.Instant

/** The Kp list from the cache only, without the network: the Day by hours widget is drawn also where the network is not allowed (the day arrows); the worker keeps the cache fresh. */
internal fun cachedAuroraKp():AuroraKp? =
    NetCache.read(KpUrl,6*3600L)?.let { b -> runCatching { AuroraKp(parseKp(String(b,Charsets.UTF_8)),Instant.now()) }.getOrNull() }?.takeIf { it.points.isNotEmpty() }
