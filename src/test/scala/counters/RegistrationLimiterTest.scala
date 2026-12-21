package counters

import counters.tools.RegistrationLimiter
import org.scalatest.matchers.should
import org.scalatest.wordspec.AnyWordSpec

import java.time.{Duration, Instant}

class RegistrationLimiterTest extends AnyWordSpec with should.Matchers {

  class Fixture(perClient: Int, perDay: Int) {
    var time    = Instant.parse("2026-12-21T12:00:00Z")
    val limiter = RegistrationLimiter(RegistrationLimitsConfig(perClient, perDay), () => time)

    def from(ip: String): Boolean = limiter.tryAcquire(Some(ip))
  }

  "RegistrationLimiter" should {
    "limit each client over the last 24 hours" in new Fixture(2, 100) {
      List.fill(3)(from("1.1.1.1")) shouldBe List(true, true, false)
      from("1.1.1.2") shouldBe true
      time = time.plus(Duration.ofHours(23))
      from("1.1.1.1") shouldBe false
      time = time.plus(Duration.ofHours(2))
      from("1.1.1.1") shouldBe true
    }
    "limit all the clients together" in new Fixture(2, 3) {
      List("1.1.1.1", "1.1.1.2", "1.1.1.3", "1.1.1.4").map(from) shouldBe List(true, true, true, false)
    }
    "take an IPv6 /64 network as one client" in new Fixture(1, 100) {
      from("2001:db8:0:1::1") shouldBe true
      from("2001:db8:0:1:ffff::2") shouldBe false
      from("2001:db8:0:2::1") shouldBe true
    }
    "take the clients without any valid address as one" in new Fixture(1, 100) {
      limiter.tryAcquire(None) shouldBe true
      from("not an address") shouldBe false
    }
  }
}
