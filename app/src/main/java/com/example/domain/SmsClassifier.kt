package com.example.domain

import android.telephony.PhoneNumberUtils
import android.telephony.SmsMessage
import com.example.data.local.entity.MessageCategory
import java.util.Locale

data class SmsSegmentInfo(
  val messageCount: Int,
  val codeUnitsUsed: Int,
  val codeUnitsRemaining: Int,
  val isUnicode: Boolean,
)

object SmsClassifier {
  private val otpKeywordRegex =
    Regex(
      """\b(otp|code|verification|verify|passcode|pin|2fa|auth|login|security)\b""",
      RegexOption.IGNORE_CASE,
    )
  private val otpDigitsRegex = Regex("""\b(\d{4,8})\b""")

  private val transactionRegex =
    Regex(
      """\b(debited|credited|payment|paid|txn|transaction|balance|account|card|invoice|receipt|order|shipped|delivered|refund|bank|usd|eur|gbp|inr|\$\d+)\b""",
      RegexOption.IGNORE_CASE,
    )

  private val promotionRegex =
    Regex(
      """\b(sale|discount|offer|promo|coupon|deal|unsubscribe|stop to opt|limited time|save \d+%|free shipping|shop now)\b""",
      RegexOption.IGNORE_CASE,
    )

  fun normalizePhoneNumber(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val normalized = PhoneNumberUtils.normalizeNumber(trimmed)
    val digits = normalized.filter { it.isDigit() }
    return when {
      digits.length >= 10 -> digits.takeLast(10)
      digits.isNotEmpty() -> digits
      else -> trimmed.lowercase(Locale.ROOT)
    }
  }

  fun extractOtp(body: String): String? {
    if (!otpKeywordRegex.containsMatchIn(body)) return null
    return otpDigitsRegex.find(body)?.groupValues?.getOrNull(1)
  }

  fun classify(body: String, isContact: Boolean): MessageCategory {
    if (extractOtp(body) != null) return MessageCategory.OTP
    if (transactionRegex.containsMatchIn(body)) return MessageCategory.TRANSACTION
    if (promotionRegex.containsMatchIn(body)) return MessageCategory.PROMOTION
    return if (isContact) MessageCategory.PERSONAL else MessageCategory.OTHER
  }

  fun calculateSegments(text: String): SmsSegmentInfo {
    if (text.isEmpty()) {
      return SmsSegmentInfo(messageCount = 1, codeUnitsUsed = 0, codeUnitsRemaining = 160, isUnicode = false)
    }
    return try {
      val result = SmsMessage.calculateLength(text, false)
      SmsSegmentInfo(
        messageCount = result[0].coerceAtLeast(1),
        codeUnitsUsed = result[1],
        codeUnitsRemaining = result[2],
        isUnicode = result[3] != SmsMessage.ENCODING_7BIT,
      )
    } catch (_: Throwable) {
      val len = text.length
      val singleLimit = 160
      val count = ((len - 1) / singleLimit) + 1
      val remaining = (count * singleLimit) - len
      SmsSegmentInfo(count, len, remaining, false)
    }
  }
}
