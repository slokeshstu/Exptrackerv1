package com.expensetracker.autofetch.parser

import com.expensetracker.autofetch.model.TransactionSource
import com.expensetracker.autofetch.model.TransactionType

/**
 * Utility parser responsible for extracting structured expense transactions ([ParsedTransaction])
 * from unstructured financial SMS messages and push notifications.
 *
 * Designed primarily for Indian banking, credit/debit card, and UPI notification formats
 * (e.g., HDFC, ICICI, SBI, Axis, Kotak, PNB, Bank of Baroda, Paytm, PhonePe, Google Pay).
 */
object TransactionParser {

    /** Common keywords indicating an outgoing debit, card spend, UPI transfer, or expense. */
    private val debitKeywords = listOf(
        "debited", "spent", "paid", "transferred", "charged", "withdrawn", "sent", "deducted",
        "purchase", "purchased", "purchase of", "txn of", "transaction of", "txn on",
        "transaction on", "used at", "used for", "payment of", "payment to", "payment done",
        "payment successful", "auto-debited", "auto debited", "autodebited", "auto debit",
        "dr", "dr.", "debited by", "debited for", "debited with", "debited from"
    )

    /** Keywords indicating incoming funds, credits, or income. */
    private val creditKeywords = listOf(
        "credited", "received", "deposited", "refunded", "added to account",
        "cashback", "reversal", "incoming", "paid you", "sent you"
    )

    /** Standalone credit markers (e.g., "500 Cr", "Cr.") to prevent false substring matches like "Croma" or "across". */
    private val standaloneCreditRegex = Regex(
        """\bcr\b|\bcr\.\b|\bcredited\b|\bdeposited\b|\breceived\b""",
        RegexOption.IGNORE_CASE
    )

    /** Keywords indicating transaction refunds, reversals, or EMI conversions to exclude from debit ingestion. */
    private val refundKeywords = listOf(
        "refund", "refunded", "reversal", "reversed", "credited back", "converted to emi"
    )

    /** Keywords indicating non-transactional statements, bill reminders, and upcoming mandates to ignore. */
    private val statementKeywords = listOf(
        "bill generated", "amount due", "minimum due", "total due", "statement ready",
        "statement summary", "statement generated", "e-statement generated",
        "payment due", "will be debited", "mandate scheduled", "upcoming mandate"
    )

    /** Keywords identifying non-bank marketing or delivery status notifications to ignore. */
    private val ignoredThirdPartyKeywords = listOf(
        "loan reminder", "emi reminder", "order confirmed", "out for delivery", "delivered",
        "shipping update", "reward points", "scratch card", "won cashback"
    )

    /**
     * Contextual smart regex capturing amounts following debit action verbs (e.g., "debited by Rs 500", "paid 285/-", "purchase of INR 1200").
     */
    private val smartAmountRegex = Regex(
        """(?:debited|spent|paid|transferred|charged|withdrawn|sent|deducted|purchase of|purchase|txn of|transaction of|used for|payment of|payment to)\s*(?:by|with|for|an amount of|the sum of|towards)?\s*(?:INR|Rs\.?|₹)?\s*([\d,]+\.?\d*)\s*(?:/-)?""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Contextual regex capturing amounts preceding debit action verbs (e.g., "Rs. 285/- debited", "INR 500 spent").
     */
    private val reverseSmartAmountRegex = Regex(
        """(?:INR|Rs\.?|₹)?\s*([\d,]+\.?\d*)\s*(?:/-)?\s*(?:has been|is|was)?\s*(?:debited|spent|paid|transferred|charged|withdrawn|sent|deducted)""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Regex matching amounts prefixed by INR currency notations (e.g., "INR 1,450.00", "Rs. 250", "Rs 1500", "₹499", "Rs. 285/-").
     */
    private val amountRegex = Regex(
        """(?:INR\.?|Rs\.?|₹)\s*([\d,]+\.?\d*)\s*(?:/-)?""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Fallback regex matching amounts suffixed by currency or slash notations (e.g., "450.00 INR", "100 Rs", "285/-").
     */
    private val fallbackAmountRegex = Regex(
        """([\d,]+\.?\d*)\s*(?:/-|INR|Rs\.?|₹)""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Regex matching bank account numbers or card ending identifiers (e.g., "A/c ending XX1234", "Card: 5678", "A/c ...795", "A/c **4589").
     */
    private val accountRegex = Regex(
        """(?:A/c|Acct|Account|Card|Ending|xx|a/c no\.?|account no\.?|acc)\s*[:\s#\.\*]*([\dX]{2,6})""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Regex matching merchant, beneficiary name, or UPI VPA preceded by prepositional markers.
     * Note: "for" is intentionally excluded to prevent false matches against amount clauses (e.g. "debited for Rs 70.00").
     */
    private val merchantRegex = Regex(
        """(?:at|to|towards|info|vpa|in favor of|paid to)\s+([A-Za-z0-9@\.\*\-_& ]{2,40})(?:\s+on|\.|\s+ref|\s+avl|\s+balance|\s+bal|\s+upi|\s+via|\r?\n|$)""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Regex matching beneficiary names in UPI notifications where the name precedes the keyword "credited".
     */
    private val creditedMerchantRegex = Regex(
        """(?:;|\.|\s|^)\s*([A-Za-z0-9\s&]{2,32})\s+credited""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Inspects incoming text from an SMS message or push notification and parses valid bank debit transactions.
     *
     * Returns `null` if the message represents an OTP, promotional spam, bill statement, scheduled mandate,
     * or an incoming credit/refund.
     *
     * @param rawText The raw notification or SMS message body.
     * @param source The origin channel of the notification ([TransactionSource.SMS] or [TransactionSource.NOTIFICATION]).
     * @param timestamp The time in milliseconds when the transaction/message was received; defaults to [System.currentTimeMillis].
     * @return A populated [ParsedTransaction] if successfully recognized as a debit transaction, or `null` otherwise.
     */
    fun parse(
        rawText: String,
        source: TransactionSource,
        timestamp: Long = System.currentTimeMillis()
    ): ParsedTransaction? {
        val lowerText = rawText.lowercase()

        // 1. Filter out OTPs, verification messages, upcoming mandates, credit card statements, and third-party promo spam
        if (lowerText.contains("otp") ||
            lowerText.contains("one time password") ||
            lowerText.contains("verification code") ||
            lowerText.contains("is your secret code") ||
            lowerText.contains("not your request") ||
            statementKeywords.any { lowerText.contains(it) } ||
            ignoredThirdPartyKeywords.any { lowerText.contains(it) }
        ) {
            return null
        }

        // 2. Identify if this is a valid debit/expense transaction
        // First normalize credit-card mentions so words like "credit card" aren't treated as incoming credits
        var normalizedForCreditCheck = lowerText
            .replace("credit card", "card")
            .replace("credit-card", "card")
            .replace("creditcard", "card")
            .replace("cr card", "card")
            .replace("cr.", "card")

        // Handle UPI dual-verb formats (e.g. "debited for Rs ... N Santhosh Kuma credited" or "debited ... credited to VPA")
        val hasDebitVerb = debitKeywords.any { lowerText.contains(it) }
        val hasBeneficiaryCredited = normalizedForCreditCheck.contains("credited to") ||
                normalizedForCreditCheck.contains("credited in") ||
                normalizedForCreditCheck.contains("beneficiary credited") ||
                (hasDebitVerb && normalizedForCreditCheck.contains("credited"))

        if (hasBeneficiaryCredited) {
            normalizedForCreditCheck = normalizedForCreditCheck
                .replace("credited to", "beneficiary_credited")
                .replace("credited in", "beneficiary_credited")
                .replace("beneficiary credited", "beneficiary_credited")
                .replace("credited", "beneficiary_credited")
        }

        val isDebit = hasDebitVerb
        val isCredit = creditKeywords.any { normalizedForCreditCheck.contains(it) } ||
                standaloneCreditRegex.containsMatchIn(normalizedForCreditCheck)
        val isRefund = refundKeywords.any { lowerText.contains(it) }

        if (!isDebit || isCredit || isRefund) {
            return null
        }

        val type = TransactionType.DEBIT

        // 3. Extract Amount (Prioritize contextual debit-tied amounts over generic amounts to avoid matching available balance)
        // Clean out available balance substring when doing fallback searches to prevent picking account balance
        val textWithoutBalance = rawText.replace(
            Regex("""(?:avail(?:able)?\s+bal(?:ance)?|avl\s+bal|bal(?:\s+is)?)\s*[:\-]?\s*(?:INR|Rs\.?|₹)?\s*[\d,]+\.?\d*""", RegexOption.IGNORE_CASE),
            ""
        )

        val amountMatch = smartAmountRegex.find(rawText)
            ?: reverseSmartAmountRegex.find(rawText)
            ?: amountRegex.find(textWithoutBalance)
            ?: amountRegex.find(rawText)
            ?: fallbackAmountRegex.find(textWithoutBalance)
            ?: fallbackAmountRegex.find(rawText)
            ?: return null

        val cleanAmountStr = amountMatch.groupValues[1].replace(",", "").trim()
        val amount = cleanAmountStr.toDoubleOrNull() ?: return null

        if (amount <= 0.0) return null

        // 4. Extract Account / Card Identifier
        val accountMatch = accountRegex.find(rawText)
        val rawAccount = accountMatch?.groupValues?.get(1)?.replace("X", "", ignoreCase = true)?.trim()
        val accountOrCard = if (!rawAccount.isNullOrEmpty()) rawAccount else null

        // 5. Extract Merchant or Beneficiary
        // Prioritize credited beneficiary pattern (e.g. "; BMTC credited" or "; G SUBBARATHNAMM credited")
        val creditedMatch = creditedMerchantRegex.find(rawText)
        val creditedName = creditedMatch?.groupValues?.get(1)?.trim()

        val rawMerchant = if (!creditedName.isNullOrBlank() && isValidMerchant(creditedName)) {
            creditedName
        } else {
            val matches = merchantRegex.findAll(rawText)
            matches.map { it.groupValues[1].trim() }
                .firstOrNull { isValidMerchant(it) }
        }
        val cleanMerchant = cleanupMerchant(rawMerchant)

        // 6. Deduce Category & SubCategory
        val (category, subCategory) = CategorizationEngine.categorize(cleanMerchant.ifEmpty { rawText })

        // 7. Compute Deduplication Hash
        val dedupHash = DeduplicationEngine.generateHash(amount, accountOrCard, timestamp)

        return ParsedTransaction(
            amount = amount,
            currency = "INR",
            merchant = cleanMerchant.ifEmpty { "Merchant Expense" },
            category = category,
            subCategory = subCategory,
            accountOrCard = accountOrCard,
            type = type,
            source = source,
            rawText = rawText.trim(),
            timestamp = timestamp,
            dedupHash = dedupHash
        )
    }

    /**
     * Validates whether an extracted string candidate represents a genuine merchant or beneficiary,
     * filtering out amounts, currency prefixes, phone/PIN numbers, and bank dispute text.
     */
    private fun isValidMerchant(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.length < 2) return false
        if (trimmed.matches(Regex("""^(?:INR|Rs\.?|₹)?\s*[\d,]+(?:\.\d+)?(?:\s*/-)?$""", RegexOption.IGNORE_CASE))) return false
        if (trimmed.matches(Regex("""^[\d\s\-+]{6,}$"""))) return false
        if (trimmed.equals("dispute", ignoreCase = true) || trimmed.equals("disputes", ignoreCase = true)) return false
        if (trimmed.startsWith("A/c", ignoreCase = true) || trimmed.startsWith("Acct", ignoreCase = true)) return false
        return true
    }

    /**
     * Cleans up and sanitizes an extracted merchant or beneficiary string by stripping
     * unsupported punctuation while retaining letters, digits, and standard identifier symbols (@, ., -, _).
     */
    private fun cleanupMerchant(raw: String?): String {
        if (raw == null) return ""
        return raw.replace(Regex("""[^A-Za-z0-9@\.\-_& ]"""), "").trim()
    }
}
