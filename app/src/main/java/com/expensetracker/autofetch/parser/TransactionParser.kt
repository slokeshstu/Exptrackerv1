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

    /** Word-boundary regex matching outgoing debit, card spend, UPI transfer, or expense indicators. */
    private val debitKeywordRegex = Regex(
        """\b(?:debited|spent|paid|transferred|charged|withdrawn|sent|deducted|purchased?|txn\s+(?:of|on)|transaction\s+(?:of|on)|used\s+(?:at|for|on)|swiped|swipe\s+of|payment\s+(?:of|to|towards|done|successful)|auto[- ]?debited|auto\s+debit|transfer\s+(?:of|to|via)|dr(?:\.|\b)|debit\s+(?:of|alert)|spend\s+of)\b""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Strong outgoing debit verbs indicating money was actually debited/spent/withdrawn from an account or card.
     * Generic payment nouns (e.g. "payment of", "payment towards") are intentionally excluded so incoming
     * credit-card payment acknowledgments ("Payment of Rs 11454/- credited to your Credit Card") do not
     * neutralize "credited" keywords.
     */
    private val strongDebitVerbRegex = Regex(
        """\b(?:debited|spent|transferred|charged|withdrawn|sent|deducted|purchased|swiped|auto[- ]?debited|auto\s+debit|debit\s+(?:of|alert)|spend\s+of)\b""",
        RegexOption.IGNORE_CASE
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

    /** Keywords indicating future/scheduled debits, auto-pay mandates, or advance notifications to reject. */
    private val futureDebitKeywords = listOf(
        "will be deducted", "will be debited", "will be charged", "will be paid",
        "will be collected", "will be transferred", "will be auto-debited", "will be auto debited",
        "will be autodebited", "will be processed", "will be withdrawn", "will be presented",
        "will be sent", "will get deducted", "will get debited",
        "shall be deducted", "shall be debited", "shall be charged", "shall be paid",
        "to be deducted", "to be debited", "to be charged", "to be paid",
        "scheduled to be debited", "scheduled to be deducted", "scheduled to be charged",
        "scheduled for debit", "scheduled for deduction",
        "mandate scheduled", "upcoming mandate", "autopay scheduled", "auto-pay scheduled",
        "standing instruction scheduled", "si scheduled", "mandate reminder", "autopay reminder",
        "si reminder", "pre-debit notification", "pre-debit alert", "pre-debit",
        "upcoming debit", "upcoming deduction", "upcoming auto-debit", "mandate request"
    )

    /** Regex matching future tense debit or deduction statements (e.g., "will be deducted", "scheduled to be debited"). */
    private val futureDebitRegex = Regex(
        """\b(?:will\s+be|shall\s+be|will\s+get|scheduled\s+to\s+be|scheduled\s+for|scheduled\s+on|to\s+be|is\s+scheduled\s+to|is\s+scheduled\s+for)\s+(?:debited|deducted|charged|withdrawn|paid|transferred|collected|processed|auto[- ]?debited)""",
        RegexOption.IGNORE_CASE
    )

    /** Regex matching mandate / autopay reminders and pre-debit notifications. */
    private val mandateReminderRegex = Regex(
        """\b(?:pre-debit|upcoming\s+(?:mandate|debit|deduction|auto[- ]?debit|payment)|mandate\s+(?:scheduled|reminder|alert|request|notification)|(?:autopay|auto[- ]?pay|standing\s+instruction|si)\s+(?:scheduled|reminder|alert))\b""",
        RegexOption.IGNORE_CASE
    )

    /** Keywords indicating non-transactional statements, credit card bills, and payment due reminders to ignore. */
    private val statementKeywords = listOf(
        "credit card statement", "card statement", "account statement", "bank statement",
        "e-statement", "estatement", "monthly statement",
        "statement generated", "statement has been generated", "statement is generated",
        "statement ready", "statement is ready", "statement summary", "statement of account",
        "statement for card", "statement for your card", "statement for your account",
        "statement for a/c", "view statement", "download statement",
        "bill generated", "bill has been generated", "bill is generated", "bill due",
        "credit card bill", "e-bill", "ebill", "bill summary",
        "total amount due", "total due", "tot due", "minimum amount due", "minimum due",
        "min amount due", "min due", "payment due date", "payment due", "payment is due",
        "due date is", "due date:", "due date", "due on", "due by",
        "pay by", "payable by", "total outstanding", "current outstanding",
        "outstanding amount", "outstanding balance", "amount payable",
        "kindly pay", "please pay", "request you to pay", "pay immediately"
    )

    /** Regex matching statement and billing reminder headers and total due clauses. */
    private val statementRegex = Regex(
        """\b(?:credit\s+card|card|account|e-?)\s+statement\b|\bstatement\s+(?:generated|ready|summary|of|for)\b|\b(?:total|minimum|min)\s+(?:amount\s+)?due\b|\bdue\s+date\b|\b(?:total|current)\s+outstanding\b|\bbill\s+(?:generated|due|summary)\b""",
        RegexOption.IGNORE_CASE
    )

    /** Keywords identifying non-bank marketing or delivery status notifications to ignore. */
    private val ignoredThirdPartyKeywords = listOf(
        "loan reminder", "emi reminder", "order confirmed", "out for delivery", "delivered",
        "shipping update", "reward points", "scratch card", "won cashback"
    )

    /**
     * Regex matching balance / credit-limit clauses so available balances (e.g. "Avl Bal Rs:30645.17",
     * "Avl Lmt Rs 50,000") are stripped before amount extraction and credit/debit classification.
     */
    private val balanceClauseRegex = Regex(
        """(?:avail(?:able)?\.?\s*(?:bal(?:ance)?|credit\s+limit|limit|lmt)|avl\.?\s*(?:bal(?:ance)?|lmt|limit)|clear\s+bal(?:ance)?|total\s+bal(?:ance)?|curr(?:ent)?\s+bal(?:ance)?|closing\s+bal(?:ance)?|bal(?:ance)?(?:\s+is)?)\s*[:\-]?\s*(?:(?<![A-Za-z])(?:INR|Rs)\.?|₹)?[:\s]*[\d,]+\.?\d*(?:\s*\(?(?:cr|dr)\.?)?""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Contextual smart regex capturing currency-prefixed amounts following debit action verbs
     * (e.g., "debited by Rs 500", "Debited Rs:2500.00", "purchase of INR 1200", "swiped for Rs 450").
     */
    private val smartAmountRegex = Regex(
        """\b(?:debited|spent|paid|transferred|charged|withdrawn|sent|deducted|swiped|purchase\s+of|purchase|txn\s+of|transaction\s+of|used\s+for|used\s+at|used\s+on|payment\s+of|payment\s+to|payment\s+towards|debit\s+of)\s*(?:by|with|for|an\s+amount\s+of|the\s+sum\s+of|towards|of)?\s*(?:(?<![A-Za-z])(?:INR|Rs)\.?|₹)[:\s]*([\d,]+\.?\d*)\s*(?:/-)?""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Contextual smart regex capturing currency-suffixed amounts following debit action verbs
     * (e.g., "paid 285/-", "debited 500 INR").
     */
    private val smartSuffixAmountRegex = Regex(
        """\b(?:debited|spent|paid|transferred|charged|withdrawn|sent|deducted|swiped|purchase\s+of|purchase|txn\s+of|transaction\s+of|used\s+for|payment\s+of|debit\s+of)\s*(?:by|with|for|an\s+amount\s+of|the\s+sum\s+of|towards|of)?\s*([\d,]+\.?\d*)\s*(?:/-|(?<![A-Za-z])(?:INR|Rs\.?|₹)\b)""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Contextual regex capturing currency-prefixed amounts following debit action verbs with an intermediate date
     * (e.g., "debited on 30-Nov-26 for Rs. 500").
     */
    private val dateIntermediateSmartAmountRegex = Regex(
        """\b(?:debited|spent|paid|transferred|charged|withdrawn|sent|deducted|swiped)\s+(?:on\s+[\d]{1,2}[-/\s][A-Za-z0-9]{2,4}[-/\s][\d]{2,4}(?:\s+[\d:]{5,8})?\s+)?(?:by|with|for|an\s+amount\s+of|the\s+sum\s+of|towards)?\s*(?:(?<![A-Za-z])(?:INR|Rs)\.?|₹)[:\s]*([\d,]+\.?\d*)\s*(?:/-)?""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Contextual regex capturing currency-prefixed amounts preceding debit action verbs
     * (e.g., "Rs. 285/- debited", "INR 500 spent"). Requires currency marker to avoid matching account numbers.
     */
    private val reverseCurrencyPrefixRegex = Regex(
        """(?:(?<![A-Za-z])(?:INR|Rs)\.?|₹)[:\s]*([\d,]+\.?\d*)\s*(?:/-)?\s*(?:has\s+been|is|was)?\s*(?:debited|spent|paid|transferred|charged|withdrawn|sent|deducted|swiped)\b""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Contextual regex capturing currency/slash-suffixed amounts preceding debit action verbs
     * (e.g., "285/- debited", "500 INR spent"). Requires suffix marker to avoid matching account numbers.
     */
    private val reverseCurrencySuffixRegex = Regex(
        """([\d,]+\.?\d*)\s*(?:/-|(?<![A-Za-z])(?:INR|Rs\.?|₹))\s*(?:has\s+been|is|was)?\s*(?:debited|spent|paid|transferred|charged|withdrawn|sent|deducted|swiped)\b""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Regex matching amounts prefixed by INR currency notations (e.g., "INR 1,450.00", "Rs:2500.00", "Rs. 250", "Rs 1500", "₹499", "Rs. 285/-").
     */
    private val amountRegex = Regex(
        """(?:(?<![A-Za-z])(?:INR|Rs)\.?|₹)[:\s]*([\d,]+\.?\d*)\s*(?:/-)?""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Fallback regex matching amounts suffixed by currency or slash notations (e.g., "450.00 INR", "100 Rs", "285/-").
     */
    private val fallbackAmountRegex = Regex(
        """([\d,]+\.?\d*)\s*(?:/-|(?<![A-Za-z])(?:INR|Rs\.?|₹)\b)""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Last-resort regex for bare amounts explicitly tied to a debit preposition (never matches account numbers or dates).
     */
    private val bareSmartAmountRegex = Regex(
        """\b(?:debited|spent|paid|transferred|charged|withdrawn|sent|deducted|swiped)\s+(?:by|with|for|an\s+amount\s+of|the\s+sum\s+of|towards)\s+([\d,]+\.?\d*)(?![-/]\d)""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Regex matching bank account numbers or card ending identifiers (e.g., "Acct XX795", "A/c ending XX1234", "Card: 5678", "A/c ...795", "A/c **4589", "A/c 8803").
     */
    private val accountRegex = Regex(
        """(?:A/c|Acct|Account|Card|Ending|a/c no\.?|account no\.?|acc|card no\.?)\s*(?:ending (?:in|with)?\s*)?[:\s#\.\*]*([0-9xX\*]{2,16})""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Regex matching merchant, beneficiary name, or UPI VPA preceded by prepositional markers.
     * Note: "for" is intentionally excluded to prevent false matches against amount clauses (e.g. "debited for Rs 70.00").
     */
    private val merchantRegex = Regex(
        """(?:at|to|towards|info|vpa|in favor of|paid to)\s*[:\-]?\s+([A-Za-z0-9@\.\*\-_&'/ ]{2,50}?)(?:\s+on|\.|\s+ref|\s+avl|\s+balance|\s+bal|\s+via|\r?\n|$)""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Regex matching beneficiary names in UPI/NEFT/IMPS notifications where the name precedes the keyword "credited".
     * Covers: "; Daily Fresh credited", "; BMTC credited", ". Flipkart Paymen credited", "on 19-Nov-26; Daily Fresh credited"
     */
    private val creditedMerchantRegex = Regex(
        """(?:[;,\.\n\r]|\bon\s+[\w\-]+[;,\s]+|\bto\s+)\s*([A-Za-z0-9&'\.\*\-_ ]{2,50}?)\s+credited""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Regex matching beneficiary names following "credited to" or "credited in".
     */
    private val creditedToBeneficiaryRegex = Regex(
        """credited\s+(?:to|in)\s+([A-Za-z0-9@\.\*\-_&'/ ]{2,50}?)(?:\s+on|\s+ref|\s+avl|\s+balance|\s+bal|\s+upi|\.|\r?\n|$)""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Regex matching ICICI credit card UPI pattern:
     * e.g. "for UPI-321765832942-Amazon. To dispute call..." or "for UPI-0123-Swiggy"
     */
    private val iciciUpiCardMerchantRegex = Regex(
        """for\s+UPI-[\d]+-([A-Za-z0-9@\.\*\-_&'/ ]{2,50}?)(?:\.|\s+To\s+dispute|\s+Call|\r?\n|$)""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Checks whether a message contains debit keywords (excluding future-tense phrasing).
     */
    fun hasDebitIndicator(text: String): Boolean {
        val lower = text.lowercase()
        val textWithoutFutureDebits = lower.replace(
            Regex("""\b(?:will\s+be|shall\s+be|will\s+get|to\s+be|scheduled\s+to\s+be)\s+[a-z\-]+"""),
            " "
        )
        return debitKeywordRegex.containsMatchIn(textWithoutFutureDebits)
    }

    /**
     * Checks if a message represents a credit card bill payment credit / acknowledgment
     * (e.g., "Credit card payment of Rs 11454/- credited", "Payment credited to your Credit Card")
     * rather than an outgoing expense.
     *
     * Bank-account or card debit SMS messages that explicitly state an account/card was debited
     * or spent from (e.g. "Acct XX795 debited for Rs 11454 towards Credit Card") are NOT rejected here.
     */
    fun isCreditCardPaymentCreditMessage(text: String): Boolean {
        val lower = text.lowercase()

        val hasCardMention = Regex(
            """\b(?:credit\s*[-]?\s*card|creditcard|cc|card)\b""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(lower)
        if (!hasCardMention) return false

        // Genuine debit alerts (e.g. "Acct XX795 debited ... towards Credit Card" or "Card XX1234 debited ...; Shop credited")
        val hasExplicitDebitExecution = Regex(
            """\b(?:debited|deducted|withdrawn|spent|charged|swiped|auto[- ]?debited)\b""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(lower)
        if (hasExplicitDebitExecution) return false

        val ccPaymentCreditRegex = Regex(
            """\b(?:credit\s*[-]?\s*card|creditcard)\s+(?:bill\s+)?payment\b.{0,80}\b(?:credited|received|acknowledged|settled|updated|successful|processed)\b""" +
                """|\b(?:credit\s*[-]?\s*card|creditcard|card)\b.{0,50}\bpayment\b.{0,40}\b(?:credited|received)\b""" +
                """|\bpayment\b.{0,60}\b(?:credited|received)\b.{0,60}\b(?:credit\s*[-]?\s*card|creditcard|card)\b""" +
                """|(?:your\s+)?(?:[a-z]+\s+){0,2}(?:credit\s*[-]?\s*card|creditcard|card)\s*(?:no\.?|number|ending(?:\s+in|\s+with)?\s*)?(?:[x\*]*\d{2,6})?\s*(?:account|a/c)?\s*(?:has\s+been\s+|is\s+|was\s+)?credited\b""" +
                """|\bcredited\s+(?:to|in|into|on|towards)\s+(?:your\s+)?(?:[a-z]+\s+){0,3}(?:credit\s*[-]?\s*card|creditcard|card)\b""" +
                """|\bthank\s+you\s+for\s+(?:your\s+|the\s+)?payment\b.{0,60}\b(?:credit\s*[-]?\s*card|creditcard|card)\b""" +
                """|\bpayment\s+(?:of\s+[^.\n]{1,30}\s+)?(?:towards|for|on)\s+(?:your\s+)?(?:[a-z]+\s+){0,3}(?:credit\s*[-]?\s*card|creditcard)\s+(?:is\s+|has\s+been\s+)?(?:received|credited|successful|processed|acknowledged)\b""",
            RegexOption.IGNORE_CASE
        )

        return ccPaymentCreditRegex.containsMatchIn(lower)
    }

    /**
     * Checks if a message body represents an upcoming mandate, future/scheduled debit,
     * or a statement / bill payment due notification that must NEVER be recorded as an expense.
     */
    fun isFutureOrStatementMessage(text: String): Boolean {
        val lower = text.lowercase()

        if (futureDebitKeywords.any { lower.contains(it) } ||
            futureDebitRegex.containsMatchIn(lower) ||
            mandateReminderRegex.containsMatchIn(lower)
        ) {
            return true
        }

        if (statementKeywords.any { lower.contains(it) } ||
            statementRegex.containsMatchIn(lower)
        ) {
            return true
        }

        return false
    }

    /**
     * Checks if a message body represents a merchant order/policy confirmation,
     * payment receipt, or non-bank acknowledgment (e.g. from PolicyBazaar, Swiggy, Amazon, Flipkart)
     * that must NEVER be recorded as a bank expense.
     */
    fun isMerchantConfirmationMessage(text: String): Boolean {
        val lower = text.lowercase()

        // 1. PolicyBazaar confirmation & receipt indicators
        if (lower.contains("policybazaar") || lower.contains("policy bazaar") ||
            lower.contains("pbzr.in") || lower.contains("pbzr")
        ) {
            val hasReceiptIndicators = lower.contains("policy no") ||
                    lower.contains("policy number") ||
                    lower.contains("proposal no") ||
                    lower.contains("proposal number") ||
                    lower.contains("insurance policy") ||
                    lower.contains("view policy") ||
                    lower.contains("download policy") ||
                    lower.contains("download receipt") ||
                    lower.contains("premium received") ||
                    lower.contains("payment received") ||
                    lower.contains("premium paid") ||
                    lower.contains("renewal") ||
                    lower.contains("thank you") ||
                    lower.contains("receipt for") ||
                    lower.contains("pbzr.in") ||
                    lower.contains("pbzr") ||
                    lower.contains("dear customer") ||
                    lower.contains("policy document") ||
                    lower.contains("sum insured") ||
                    lower.contains("coverage")

            if (hasReceiptIndicators) {
                return true
            }

            // A genuine bank debit has bank format (e.g. "ICICI Bank Acct XX795 debited for Rs..." or "Sent Rs... from HDFC Bank A/c...")
            val hasGenuineBankDebitFormat = Regex("""\b(?:icici|hdfc|sbi|axis|kotak|pnb|bob|bank)\b.*\b(?:acct|a/c|account)\b.*(?:\bdebited\b|\bsent\s+(?:rs|inr|₹))""", RegexOption.IGNORE_CASE).containsMatchIn(text) ||
                    Regex("""\b(?:acct|a/c|account)\b.*(?:\bdebited\b|\bsent\s+(?:rs|inr|₹))""", RegexOption.IGNORE_CASE).containsMatchIn(text) ||
                    Regex("""\b(?:sent\s+(?:rs|inr|₹)\.?\s*[\d,]+\.?\d*)\b.*\b(?:from\s+)?(?:hdfc|icici|sbi|axis|kotak|bank)\b.*\b(?:acct|a/c|account)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)
            if (!hasGenuineBankDebitFormat) {
                return true
            }
        }

        // 2. Generic merchant order/ticket/booking confirmations
        val merchantReceiptRegex = Regex(
            """\b(?:order\s+(?:confirmed|placed|delivered|received)|booking\s+confirmed|ticket\s+confirmed|recharge\s+(?:successful|of)|thank\s+you\s+for\s+(?:your\s+)?(?:payment|order|choosing)|we\s+have\s+received\s+your\s+payment|payment\s+received\s+towards\s+your\s+(?:order|policy))\b""",
            RegexOption.IGNORE_CASE
        )
        if (merchantReceiptRegex.containsMatchIn(lower)) {
            val hasGenuineBankDebitFormat = Regex("""\b(?:icici|hdfc|sbi|axis|kotak|pnb|bob|bank)\b.*\b(?:acct|a/c|account)\s+(?:xx|no|ending|\d+).*\bdebited\b""", RegexOption.IGNORE_CASE).containsMatchIn(text) ||
                    Regex("""\b(?:acct|a/c|account)\s+(?:xx|no|ending|\d+).*\bdebited\s+for\s+(?:rs|inr|₹)""", RegexOption.IGNORE_CASE).containsMatchIn(text)
            if (!hasGenuineBankDebitFormat) {
                return true
            }
        }

        return false
    }

    /**
     * Checks if a message represents an OTP (One Time Password), verification code, or authentication alert.
     * Note: We do NOT use a naive substring match like `contains("otp")` because genuine transactions
     * can contain "otp" in merchant/beneficiary names (e.g. "KOTAK 811 OTP PGN", "HOTPOT", "PHOTOPOINT")
     * or within transaction reference identifiers.
     */
    fun isOtpMessage(text: String): Boolean {
        val lower = text.lowercase()

        // 1. Explicit multi-word authentication terms
        if (lower.contains("one time password") ||
            lower.contains("verification code") ||
            lower.contains("security code") ||
            lower.contains("secret code") ||
            lower.contains("login code") ||
            lower.contains("is your secret code")
        ) {
            return true
        }

        // 2. Warnings advising never to share OTP / credentials
        val doNotShareOtpRegex = Regex(
            """\b(?:do\s+not|never|don't|not)\s+(?:share|disclose|reveal)\s+(?:your\s+)?(?:otp|code|password|pin|mpin)\b""",
            RegexOption.IGNORE_CASE
        )
        if (doNotShareOtpRegex.containsMatchIn(lower)) {
            return true
        }

        // 3. Patterns where OTP is specified as a code or instruction
        // e.g. "is your OTP", "OTP is 123456", "OTP: 123456", "use OTP 123456", "123456 is OTP", "OTP for txn ... is 123456"
        val otpPatternRegex = Regex(
            """\b(?:is\s+(?:your\s+)?otp\b|otp\s*(?:is|:|-)\s*\d{4,8}\b|use\s+otp\s+\d{4,8}\b|\d{4,8}\s+is\s+(?:your\s+)?otp\b|otp\s+for\s+(?:your\s+)?(?:transaction|txn|login|verification|card)\b|enter\s+(?:the\s+)?otp\b|valid\s+for\s+\d+\s+min(?:ute)?s?\b)""",
            RegexOption.IGNORE_CASE
        )
        if (otpPatternRegex.containsMatchIn(lower)) {
            return true
        }

        return false
    }

    /**
     * Inspects incoming text from an SMS message or push notification and parses valid bank debit transactions.
     *
     * Returns `null` if the message represents an OTP, promotional spam, bill statement, scheduled mandate,
     * merchant confirmation, or an incoming credit/refund.
     *
     * @param rawText The raw notification or SMS message body.
     * @param source The origin channel of the notification ([TransactionSource.SMS] or [TransactionSource.NOTIFICATION]).
     * @param timestamp The time in milliseconds when the transaction/message was received; defaults to [System.currentTimeMillis].
     * @param sender The originating SMS sender address or header (e.g. "VK-ICICIB", "VM-POLBAZ"); optional.
     * @return A populated [ParsedTransaction] if successfully recognized as a debit transaction, or `null` otherwise.
     */
    fun parse(
        rawText: String,
        source: TransactionSource,
        timestamp: Long = System.currentTimeMillis(),
        sender: String? = null
    ): ParsedTransaction? {
        val lowerText = rawText.lowercase()

        // If this is an SMS and sender is provided, strictly ensure the sender is a recognized bank/financial institution
        if (source == TransactionSource.SMS && !sender.isNullOrBlank()) {
            if (!BankSenderValidator.isBankSender(sender)) {
                return null
            }
        }

        // 1. Filter out OTPs, verification messages, upcoming mandates, credit card statements,
        // credit card payment credits, merchant confirmations, and third-party promo spam
        if (isOtpMessage(rawText) ||
            isFutureOrStatementMessage(lowerText) ||
            isCreditCardPaymentCreditMessage(rawText) ||
            isMerchantConfirmationMessage(lowerText) ||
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
            .replace("cr. card", "card")
            .replace("cr card", "card")

        // Strip out future-tense phrases before checking debit keywords so phrases like "will be deducted"
        // or "scheduled to be charged" are never mistaken for completed debit executions
        val textWithoutFutureDebits = lowerText.replace(
            Regex("""\b(?:will\s+be|shall\s+be|will\s+get|to\s+be|scheduled\s+to\s+be)\s+[a-z\-]+"""),
            " "
        )
        val hasDebitVerb = debitKeywordRegex.containsMatchIn(textWithoutFutureDebits)
        val hasStrongDebitVerb = strongDebitVerbRegex.containsMatchIn(textWithoutFutureDebits)

        // In UPI and Indian bank debit SMS, messages frequently state the beneficiary has been credited
        // e.g., "debited for Rs 67.00; Daily Fresh credited" or "debited ... credited to VPA"
        // Also available balances often state "(Cr)" or "Cr." or "CR" (e.g. "Bal: Rs 5000 Cr")
        // Only neutralize balance statements and beneficiary credit clauses when a STRONG debit verb is present
        // (and never strip credits directed to the user's own card/account).
        if (hasStrongDebitVerb) {
            normalizedForCreditCheck = normalizedForCreditCheck
                .replace(balanceClauseRegex, " ")
                .replace(Regex("""\b(?:cr|dr)\b""", RegexOption.IGNORE_CASE), " ")
                .replace("beneficiary credited", " ")
                .replace("payment received by", " ")
                .replace("received by", " ")
                .replace(
                    Regex(
                        """\bcredited\s+(?:to|in)\s+(?!your\b|a/c\b|acct\b|account\b|card\b)[A-Za-z0-9@\.\*\-_&'/ ]{2,50}""",
                        RegexOption.IGNORE_CASE
                    ),
                    " "
                )
                .replace(
                    Regex(
                        """(?:[;,\.\n\r]|\bon\s+[\w\-]+[;,\s]+|\bto\s+)\s*(?!your\b|a/c\b|acct\b|account\b|card\b)[A-Za-z0-9&'\.\*\-_ ]{2,50}?\s+credited\b""",
                        RegexOption.IGNORE_CASE
                    ),
                    " "
                )
        }

        val isDebit = hasDebitVerb
        val isCredit = creditKeywords.any { normalizedForCreditCheck.contains(it) } ||
                standaloneCreditRegex.containsMatchIn(normalizedForCreditCheck)
        val isRefund = refundKeywords.any { lowerText.contains(it) }

        if (!isDebit || isCredit || isRefund) {
            return null
        }

        val type = TransactionType.DEBIT

        // 3. Extract Amount (Strip available balance/limit first, then prioritize currency-anchored debit-verb matches)
        val textWithoutBalance = rawText.replace(balanceClauseRegex, "")

        val amountMatch = smartAmountRegex.find(textWithoutBalance)
            ?: smartSuffixAmountRegex.find(textWithoutBalance)
            ?: reverseCurrencyPrefixRegex.find(textWithoutBalance)
            ?: reverseCurrencySuffixRegex.find(textWithoutBalance)
            ?: dateIntermediateSmartAmountRegex.find(textWithoutBalance)
            ?: amountRegex.find(textWithoutBalance)
            ?: fallbackAmountRegex.find(textWithoutBalance)
            ?: bareSmartAmountRegex.find(textWithoutBalance)
            ?: return null

        val cleanAmountStr = amountMatch.groupValues[1].replace(",", "").trim()
        val amount = cleanAmountStr.toDoubleOrNull() ?: return null

        if (amount <= 0.0) return null

        // 4. Extract Account / Card Identifier
        val accountMatch = accountRegex.find(rawText)
        val rawAccount = accountMatch?.groupValues?.get(1)
            ?.replace("X", "", ignoreCase = true)
            ?.replace("*", "")
            ?.trim()
        val accountOrCard = if (!rawAccount.isNullOrEmpty()) rawAccount else null

        // 5. Extract Merchant or Beneficiary
        // Prioritize ICICI Card UPI pattern (e.g. "for UPI-321765832942-Amazon")
        // and credited beneficiary patterns (e.g. "; Daily Fresh credited" or "credited to Swiggy")
        val iciciCardMatch = iciciUpiCardMerchantRegex.find(rawText)
        val creditedMatch = creditedMerchantRegex.find(rawText)
            ?: creditedToBeneficiaryRegex.find(rawText)
        val candidateName = iciciCardMatch?.groupValues?.get(1)?.trim()
            ?: creditedMatch?.groupValues?.get(1)?.trim()

        val rawMerchant = if (!candidateName.isNullOrBlank() && isValidMerchant(candidateName)) {
            candidateName
        } else {
            val matches = merchantRegex.findAll(rawText)
            matches.map { it.groupValues[1].trim() }
                .firstOrNull { isValidMerchant(it) }
        }
        val cleanMerchant = cleanupMerchant(rawMerchant)

        // 6. Deduce Category
        val category = CategorizationEngine.categorize(cleanMerchant.ifEmpty { rawText })

        // 7. Compute Deduplication Hash
        val dedupHash = DeduplicationEngine.generateHash(amount, accountOrCard, timestamp)

        return ParsedTransaction(
            amount = amount,
            currency = "INR",
            merchant = cleanMerchant.ifEmpty { "Merchant Expense" },
            category = category,
            subCategory = "",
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
        if (trimmed.contains("dispute", ignoreCase = true) || trimmed.contains("disputes", ignoreCase = true)) return false
        if (trimmed.contains("SMS BLOCK", ignoreCase = true) || trimmed.contains("BLOCK UPI", ignoreCase = true) || trimmed.contains("BLOCK 7", ignoreCase = true)) return false
        if (trimmed.startsWith("A/c", ignoreCase = true) || trimmed.startsWith("Acct", ignoreCase = true)) return false
        if (trimmed.equals("UPI", ignoreCase = true) || trimmed.equals("IMPS", ignoreCase = true) || trimmed.equals("NEFT", ignoreCase = true)) return false
        return true
    }

    /**
     * Cleans up and sanitizes an extracted merchant or beneficiary string by stripping
     * unsupported punctuation while retaining letters, digits, and standard identifier symbols (@, ., -, _).
     */
    private fun cleanupMerchant(raw: String?): String {
        if (raw == null) return ""
        var cleaned = raw.trim()

        // Handle UPI hyphenated identifier like UPI-321765832942-Amazon
        val upiHyphenMatch = Regex("""^UPI-\d+-(.+)$""", RegexOption.IGNORE_CASE).find(cleaned)
        if (upiHyphenMatch != null) {
            cleaned = upiHyphenMatch.groupValues[1].trim()
        }

        // Handle path-based identifiers like UPI/swiggy@icici/123456 or BIL/ELECTRICITY/123
        if (cleaned.contains("/")) {
            val parts = cleaned.split("/").map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size >= 2 && parts[0].matches(Regex("""^(?:UPI|IMPS|NEFT|BIL|RTGS|NACH|ECS)$""", RegexOption.IGNORE_CASE))) {
                val candidate = parts[1]
                if (!candidate.matches(Regex("""^\d{5,}$"""))) {
                    cleaned = candidate
                } else if (parts.size >= 3 && !parts[2].matches(Regex("""^\d{5,}$"""))) {
                    cleaned = parts[2]
                }
            }
        }

        cleaned = cleaned
            .replace(Regex("""^[:\-\s]+"""), "")
            .replace(Regex("""[:\-\s]+$"""), "")
            .replace(Regex("""[^A-Za-z0-9@\.\-_&' ]"""), "")
            .trim()

        if (cleaned.startsWith("VPA ", ignoreCase = true)) {
            cleaned = cleaned.substring(4).trim()
        }

        return cleaned
    }
}
