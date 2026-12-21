/*
 * Copyright 2020-2026 David Crosson
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package counters.tools

import counters.RegistrationLimitsConfig

import java.net.{Inet6Address, InetAddress}
import java.time.{Duration, Instant}
import scala.util.Try

/** Registrations are public and send an email to any given address : limited over the last 24 hours, for each client and for
  * all of them. Kept in memory, never more than `perDay` entries.
  */
class RegistrationLimiter(limits: RegistrationLimitsConfig, now: () => Instant = () => Instant.now()) {
  private var attempts = Vector.empty[(String, Instant)]

  /** A refused attempt isn't counted */
  def tryAcquire(ipAddress: Option[String]): Boolean = synchronized {
    val client = RegistrationLimiter.client(ipAddress)
    val since  = now().minus(Duration.ofDays(1))
    attempts = attempts.filter((_, when) => when.isAfter(since))
    val allowed = attempts.size < limits.perDay && attempts.count((who, _) => who == client) < limits.perClientPerDay
    if (allowed) attempts = attempts :+ (client -> now())
    allowed
  }
}

object RegistrationLimiter {

  /** IPv6 clients are given a whole /64 network at least, any of its addresses is the same client */
  def client(ipAddress: Option[String]): String =
    ipAddress.flatMap(ip => Try(InetAddress.ofLiteral(ip)).toOption) match {
      case Some(ip: Inet6Address) => ip.getAddress.take(8).map(byte => f"$byte%02x").mkString
      case Some(ip)               => ip.getHostAddress
      case None                   => "unknown"
    }
}
