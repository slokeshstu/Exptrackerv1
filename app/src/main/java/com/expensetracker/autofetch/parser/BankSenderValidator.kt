package com.expensetracker.autofetch.parser

/**
 * Validates whether an incoming SMS sender (originating address / TRAI header)
 * represents a legitimate bank, credit card issuer, or UPI payment network.
 *
 * Handles standard TRAI headers (e.g. "AD-ICICIT-S", "JX-HDFCBK-T", "VK-ICICIB", "BP-ICICIT-S")
 * while strictly rejecting non-bank merchants, aggregators, brokers, and personal numbers.
 */
object BankSenderValidator {

    /**
     * Explicitly blocked non-bank merchant, broker, and aggregator keywords in SMS sender IDs.
     * Any SMS from a sender containing these tokens is IMMEDIATELY rejected.
     */
    private val blockedMerchantTokens = listOf(
        // Insurance & Brokers
        "POLBAZ", "PLCYBZ", "POLICY", "PBZ", "PAISAB", "BANKBAZ", "BAZAAR", "INSUR",
        "COVER360", "ACKO", "DIGIT", "TURTLE", "RENEWB", "TATA_AIG", "MAXLIF", "HDFCLF",
        "ICICIPRU", "SBILIFE", "BAJAJAL", "BAJLIF",

        // E-Commerce, Retail & Pharmacies
        "FLPKRT", "FLIPKT", "AMAZON", "AMZN", "MYNTRA", "AJIO", "TATANEU", "MEESHO",
        "NYKAA", "SHOPSY", "SNAPDL", "JIOMRT", "DMART", "BIGBSK", "BBNOW", "BLINKT",
        "ZEPTO", "INSTAM", "DUNZO", "APLPHR", "APOLLO", "PHARME",

        // Food & Dining
        "SWIGGY", "ZOMATO", "DOMINO", "PIZZA", "MCDONL", "KFC", "BURGER", "EATS",

        // Travel, Cabs, Ticketing
        "UBER", "OLACAB", "RAPIDO", "NAMMAY", "MAKEMY", "MMT", "GOIBIB", "YATRA",
        "EASEMY", "CLEART", "REDBS", "ABHIBU", "BOOKMY", "BMS", "PVR", "INOX",
        "CINEPOL", "IRCTC",

        // Telecom & Utilities
        "JIO", "AIRTEL", "VODAFO", "BSNL", "MTNL", "ACTFIB", "HATHWAY",
        "BESCOM", "BWSSB", "TNPCL", "GAS",

        // Investment apps & Wallets (order receipts, not bank debits)
        "CRED", "GROWW", "ZERODH", "UPSTOX", "ANGELB", "COINDC", "INDMON", "JAR",
        "KUDUMB", "KHATA", "OKCRED",

        // Tech, Streaming & Social
        "TRUECAL", "WHATSAPP", "FACEBOOK", "GOOGLE", "MICROSOFT", "APPLE",
        "NETFLIX", "HOTSTAR", "PRIME", "AHAREG", "ZEE5", "SONYLIV"
    )

    /**
     * Recognized bank identifiers in Indian TRAI headers.
     */
    private val recognizedBankCodes = listOf(
        "ICICI", "HDFC", "SBI", "AXIS", "KOTAK", "PNB", "PUNBNK", "PUNJAB", "BOB", "BARODA",
        "CANARA", "CANBNK", "UNIONB", "UBI", "INDUS", "YESB", "IDFC", "CITI", "SCB", "STANCHAR",
        "RBL", "AUBANK", "FEDBNK", "FEDERAL", "BANDHAN", "HSBC", "DBS", "IOB", "CUB", "KVB",
        "KARUR", "SIB", "UCO", "IDBI", "PAYTM", "AIRBNK", "ATMPAY", "IPPB", "AMEX", "ONECRD",
        "CENTRAL", "BOM", "MAHABK", "PSB", "JKBANK", "SARASW", "TJSB", "SVCBNK", "COSMOS",
        "CBISMS", "CORPBK", "ANDHRABK", "ALLAHABAD", "SYNDBK", "ORIENTAL", "DENABK", "VIJAYA",
        "CSBBANK", "ESAF", "EQUITAS", "UJJIVAN", "SURYODAY", "FINCARE", "JANA"
    )

    /**
     * Structural tokens indicating genuine financial institutions (banks, card issuers, UPI networks).
     */
    private val bankStructuralTokens = listOf(
        "BANK", "BNK", "BK", "CRD", "CARD", "UPI", "BHIM", "NPCI", "NB", "TXN", "ALERT"
    )

    /**
     * Returns true if the sender header represents a verified bank, credit card issuer,
     * or official payment network.
     */
    fun isBankSender(rawSender: String?): Boolean {
        if (rawSender.isNullOrBlank()) return false
        val clean = rawSender.trim().uppercase()

        // 1. Reject regular 10-digit mobile numbers or international numbers (+91...)
        // Banks in India NEVER send transactional alerts from a personal mobile number
        val digitsOnly = clean.filter { it.isDigit() }
        if (digitsOnly.length >= 10 && (clean.startsWith("+") || digitsOnly.length == 10 || clean.startsWith("91"))) {
            return false
        }

        // 2. Reject if sender contains any known merchant, broker, or aggregator
        if (blockedMerchantTokens.any { clean.contains(it) }) {
            return false
        }

        // 3. Extract the entity code from TRAI format: e.g. "AD-ICICIT-S", "JX-HDFCBK-T", "VK-ICICIB"
        // In TRAI headers, hyphens separate OperatorCircle, EntityID, and MessageCategory (T, S, P)
        val segments = clean.split("-").map { it.trim() }
        val entityCandidate = segments.firstOrNull { it.length >= 4 && it != segments.firstOrNull() }
            ?: segments.firstOrNull { it.length >= 4 }
            ?: clean

        // 4. Accept if the sender or entity candidate contains a recognized bank identifier
        if (recognizedBankCodes.any { clean.contains(it) || entityCandidate.contains(it) }) {
            return true
        }

        // 5. Accept if entity candidate ends with or contains financial/banking structural tokens
        if (bankStructuralTokens.any { entityCandidate.endsWith(it) || entityCandidate.contains(it) }) {
            return true
        }

        return false
    }
}
