package com.phishnet.demo.data

data class SmsMessage(
    val id: Int,
    val sender: String,
    val body: String,
    val timestamp: String
)

object DemoMessages {

    val curated = listOf(
        SmsMessage(
            id = 1,
            sender = "לאומי",
            body = "קוד האימות שלך הוא 847293. תוקף הקוד 5 דקות. לאומי",
            timestamp = "10:32"
        ),
        SmsMessage(
            id = 2,
            sender = "050-5551234",
            body = "הבן שלך מאושפז — צריך אישור חשבון הבנק שלך כדי לשלם את הביטוח. לחץ כאן מייד: http://bit.ly/3xF9kz",
            timestamp = "10:45"
        ),
        SmsMessage(
            id = 3,
            sender = "Israel Post",
            body = "יקר לקוח, חבילה שלך ממתינה במחסן. תשלום נדרש של 4.90 ש\"ח. נא לשלם מייד כדי לקבל את המשלוח: http://israel-post.delivery.xyz/pay",
            timestamp = "11:02"
        ),
    )
}
