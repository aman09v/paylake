package paylake.generator

import paylake.common.PaymentEvent

/** Tiny hand-written JSON encoder: the event is flat, so a library would be overkill. */
object Json {

  def encode(e: PaymentEvent): String = {
    val fields: Seq[(String, String)] = Seq(
      "event_id"     -> quote(e.eventId),
      "payment_id"   -> quote(e.paymentId),
      "merchant_id"  -> quote(e.merchantId),
      "psp"          -> quote(e.psp),
      "method"       -> quote(e.method),
      "country"      -> quote(e.country),
      "currency"     -> quote(e.currency),
      "amount_minor" -> e.amountMinor.toString,
      "status"       -> quote(e.status),
      "failure_code" -> e.failureCode.map(quote).getOrElse("null"),
      "card_token"   -> quote(e.cardToken),
      "event_time"   -> quote(e.eventTime.toString) // ISO-8601 UTC, e.g. 2026-12-07T10:15:30.123Z
    )
    fields.map { case (k, v) => quote(k) + ":" + v }.mkString("{", ",", "}")
  }

  private def quote(s: String): String = {
    val sb = new StringBuilder("\"")
    s.foreach {
      case '"'          => sb.append("\\\"")
      case '\\'         => sb.append("\\\\")
      case '\n'         => sb.append("\\n")
      case '\r'         => sb.append("\\r")
      case '\t'         => sb.append("\\t")
      case c if c < ' ' => sb.append("\\u%04x".format(c.toInt))
      case c            => sb.append(c)
    }
    sb.append('"').toString
  }
}
