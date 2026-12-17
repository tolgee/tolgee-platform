package io.tolgee.util

import com.google.common.net.InetAddresses
import com.maxmind.db.CHMCache
import com.maxmind.db.Reader
import com.maxmind.geoip2.DatabaseReader
import io.tolgee.configuration.tolgee.TolgeeProperties
import jakarta.annotation.PreDestroy
import org.springframework.stereotype.Component
import java.io.File
import java.net.InetAddress

/**
 * Resolves an IP to a coarse location using a MaxMind-format database. No database file ships with
 * Tolgee: without a configured path this resolver stays disabled and every lookup returns null, so
 * the UI falls back to showing the raw IP.
 */
@Component
class GeoIpResolver(
  private val tolgeeProperties: TolgeeProperties,
) : Logging {
  private val readerLazy = lazy { openReader() }

  fun resolve(ip: String?): GeoIpLocation? {
    val address = parseLiteral(ip) ?: return null
    val reader = readerLazy.value ?: return null

    return try {
      val response = reader.tryCity(address).orElse(null) ?: return null
      GeoIpLocation(
        countryCode = response.country?.isoCode,
        country = response.country?.name,
        city = response.city?.name,
      )
    } catch (e: Exception) {
      logger.debug("GeoIP lookup failed for $ip", e)
      null
    }
  }

  private fun openReader(): DatabaseReader? {
    val path = tolgeeProperties.authentication.sessionAudit.geoIpDatabasePath
    if (path.isNullOrBlank()) return null

    val file = File(path)
    if (!file.isFile) {
      logger.warn("GeoIP database configured at $path but no such file exists; locations disabled")
      return null
    }

    return try {
      // Read into memory rather than memory-mapping it: the file lives on a volume shared with
      // other replicas, whose init containers replace it when a new month is published, and a
      // mapping outliving the file it points at is a SIGBUS rather than an exception.
      DatabaseReader
        .Builder(file)
        .fileMode(Reader.FileMode.MEMORY)
        .withCache(CHMCache())
        .build()
        .also {
          logger.info("GeoIP database loaded from $path")
        }
    } catch (e: Exception) {
      logger.error("Failed to open GeoIP database at $path; locations disabled", e)
      null
    }
  }

  // never InetAddress.getByName: the value comes from forwarding headers and it would resolve hostnames
  private fun parseLiteral(ip: String?): InetAddress? {
    val value = ip?.trim()
    if (value.isNullOrEmpty()) return null
    return try {
      InetAddresses.forString(value)
    } catch (e: IllegalArgumentException) {
      null
    }
  }

  @PreDestroy
  fun close() {
    if (!readerLazy.isInitialized()) return
    runSentryCatching { readerLazy.value?.close() }
  }
}
