package com.example

import com.example.data.local.entity.MessageCategory
import com.example.domain.SmsClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun classifier_extractsOtpAndCategorizesAccurately() {
    assertEquals("482910", SmsClassifier.extractOtp("Your Relay verification code is 482910"))
    assertEquals(
      MessageCategory.OTP,
      SmsClassifier.classify("Your login OTP is 918273", isContact = false),
    )
    assertEquals(
      MessageCategory.TRANSACTION,
      SmsClassifier.classify("Your card was debited $42.50 at Metro Market", isContact = false),
    )
    assertEquals(
      MessageCategory.PROMOTION,
      SmsClassifier.classify("Weekend sale: save 25% with free shipping!", isContact = false),
    )
    assertEquals(
      MessageCategory.PERSONAL,
      SmsClassifier.classify("See you for coffee at 3pm", isContact = true),
    )
    assertNull(SmsClassifier.extractOtp("Call me at 5550192 later"))
  }

  @Test
  fun classifier_calculatesSmsSegmentsFallbackCleanly() {
    val shortInfo = SmsClassifier.calculateSegments("Hello there")
    assertEquals(1, shortInfo.messageCount)

    val longText = "a".repeat(200)
    val multiInfo = SmsClassifier.calculateSegments(longText)
    assertEquals(2, multiInfo.messageCount)
  }
}
