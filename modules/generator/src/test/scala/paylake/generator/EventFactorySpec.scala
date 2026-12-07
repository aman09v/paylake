package paylake.generator

import java.time.Instant

import scala.util.Random

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import paylake.common.{PaymentEvent, PaymentStatus}

class EventFactorySpec extends AnyFlatSpec with Matchers {

  private val settings = GeneratorSettings()
  private val now      = Instant.parse("2026-12-07T10:00:00Z")

  "EventFactory.pickMerchant" should "send roughly the configured share of traffic to the hot merchant" in {
    val factory = new EventFactory(new Random(1L), settings)
    val picks   = Vector.fill(20000)(factory.pickMerchant())
    val share   = picks.count(_ == factory.hotMerchant).toDouble / picks.size
    share shouldBe settings.hotMerchantShare +- 0.02
  }

  "EventFactory.paymentLifecycle" should "keep payment, merchant, amount and card identical across one payment" in {
    val factory = new EventFactory(new Random(2L), settings)
    (1 to 500).foreach { _ =>
      val events = factory.paymentLifecycle(now)
      events.map(_.paymentId).distinct should have size 1
      events.map(_.merchantId).distinct should have size 1
      events.map(_.amountMinor).distinct should have size 1
      events.map(_.cardToken).distinct should have size 1
      events.map(_.eventId).distinct should have size events.size.toLong
    }
  }

  it should "produce either a single FAILED event or AUTHORIZED followed by CAPTURED" in {
    val factory = new EventFactory(new Random(3L), settings)
    (1 to 500).foreach { _ =>
      val statuses = factory.paymentLifecycle(now).map(_.status)
      if (statuses.head == PaymentStatus.Failed) statuses shouldBe Vector(PaymentStatus.Failed)
      else statuses.take(2) shouldBe Vector(PaymentStatus.Authorized, PaymentStatus.Captured)
    }
  }

  "EventFactory.dirty" should "only ever duplicate events as exact copies, at roughly the configured rate" in {
    val factory = new EventFactory(new Random(4L), settings)
    val sent: Vector[PaymentEvent] =
      (1 to 5000).toVector.flatMap(_ => factory.dirty(factory.paymentLifecycle(now)))

    val byId = sent.groupBy(_.eventId)
    byId.values.foreach(copies => copies.distinct should have size 1)

    val duplicates = sent.size - byId.size
    (duplicates.toDouble / byId.size) shouldBe settings.duplicateRate +- 0.01
  }

  "Json.encode" should "write numbers unquoted, null for a missing failure code and an ISO-8601 event time" in {
    val e = PaymentEvent("e1", "p1", "M00001", "PIX", "INSTANT_TRANSFER", "BR", "BRL", 1234L,
      PaymentStatus.Authorized, None, "tok_abc", now)
    val json = Json.encode(e)
    json should include("\"amount_minor\":1234")
    json should include("\"failure_code\":null")
    json should include("\"event_time\":\"2026-12-07T10:00:00Z\"")
  }

  it should "escape quotes inside strings" in {
    val e = PaymentEvent("e\"1", "p1", "M00001", "PIX", "X", "BR", "BRL", 1L, "AUTHORIZED", Some("A\\B"), "t", now)
    val json = Json.encode(e)
    json should include("\"event_id\":\"e\\\"1\"")
    json should include("\"failure_code\":\"A\\\\B\"")
  }
}
