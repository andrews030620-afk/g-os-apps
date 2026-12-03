package com.example.data.local.entity

enum class MessageCategory(val label: String) {
  PERSONAL("Personal"),
  OTP("OTP & Codes"),
  TRANSACTION("Transactions"),
  PROMOTION("Promotions"),
  OTHER("General"),
}

enum class MessageStatus {
  SENDING,
  SENT,
  DELIVERED,
  FAILED,
  RECEIVED,
}

enum class ScheduledStatus {
  PENDING,
  SENDING,
  SENT,
  FAILED,
  CANCELLED,
}
