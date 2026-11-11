# Android Auto-Fetching Bank & Card Expense Tracker

A modern Android application built with **Kotlin** and **Jetpack Compose** that automatically intercepts, deduplicates, parses, categorizes, and tracks your personal bank account and credit card expenses.

---

## 🌟 Key Features

1. **Dual Ingestion Engine**:
   - **SMS Parsing**: Listens for incoming transaction messages from all major Indian banks (HDFC, ICICI, SBI, Axis, Kotak, Amex, etc.).
   - **Notification Listener**: Intercepts real-time transaction notifications from UPI apps (Google Pay, PhonePe, Paytm) and banking apps without requiring sensitive SMS permissions.
2. **Deduplication Engine**:
   - Prevents duplicate entries when a bank fires *both* an SMS and a push notification for the same transaction using a 3-minute sliding window SHA-256 hash.
3. **Smart Parser & Filter**:
   - Extracts: Amount, Currency, Merchant/Beneficiary, Account/Card last 4 digits, Debit/Credit type, and Timestamp.
   - Automatically drops OTP messages, secret codes, and non-financial promotional spam.
4. **Auto-Categorization**:
   - Classifies transactions into *Food & Dining, Groceries, Travel, Shopping, Bills & Utilities, Health, Entertainment, and Investments*.
5. **Private & Local-First Storage**:
   - All financial data is stored locally in an on-device **Room Database** (ready for SQLCipher encryption). Zero cloud syncing required.
6. **Jetpack Compose UI**:
   - Real-time monthly spend breakdown, income vs. expense dashboard, category distribution bars, and reverse-chronological transaction log.

---

## 🛠 Project Structure

```
app/src/main/java/com/expensetracker/autofetch/
├── ExpenseApplication.kt               # Application entry point & DB initialization
├── MainActivity.kt                     # Compose activity & permission handling
├── data/
│   ├── local/
│   │   ├── AppDatabase.kt              # Room Database definition & type converters
│   │   └── TransactionDao.kt           # Reactive queries & aggregations (Flow)
│   └── repository/
│       └── TransactionRepository.kt    # Repository wrapping Room operations
├── model/
│   ├── TransactionEntity.kt            # DB entity with unique dedup index
│   ├── TransactionSource.kt            # SMS | NOTIFICATION | MANUAL
│   └── TransactionType.kt              # DEBIT | CREDIT
├── parser/
│   ├── CategorizationEngine.kt         # Merchant keyword-to-category rules
│   ├── DeduplicationEngine.kt          # Sliding-window hash generator
│   ├── ParsedTransaction.kt            # Structured transaction DTO
│   └── TransactionParser.kt            # Multi-bank Regex extraction engine
├── receiver/
│   └── SmsReceiver.kt                  # BroadcastReceiver for Telephony.SMS_RECEIVED
├── service/
│   └── BankNotificationListener.kt     # NotificationListenerService for UPI & Banks
└── ui/
    ├── screens/DashboardScreen.kt      # Material 3 Compose dashboard
    ├── theme/                          # Colors, Theme, and Typography
    └── viewmodel/                      # StateFlow-based UI ViewModel
```

---

## 🚀 Getting Started

### Prerequisites
- **Android Studio**: Ladybug (2024.2.1+) or newer
- **JDK**: Version 17
- **Target SDK**: Android 15 (API 35) / Minimum SDK: Android 8.0 (API 26)

### How to Run:
1. Extract `ExpenseTrackerApp.zip` and open the folder in **Android Studio**.
2. Allow Gradle sync to complete.
3. Connect an Android phone or launch an Android Virtual Device (AVD).
4. Click **Run > Run 'app'**.

---

## ⚙️ Granting Required Permissions on Device

1. **SMS Permission**:
   - When launching the app, tap **"Grant SMS"** on the setup banner to allow `RECEIVE_SMS` and `READ_SMS`.
2. **Notification Access**:
   - Tap **"Enable Notifications"** on the setup banner. Android will open the *Device & app notifications* settings page. Find **"Bank & Card Expense Tracker"** and toggle it **ON**.
3. **Battery Optimization (Crucial for background capture)**:
   - Go to phone **Settings > Apps > Smart Expense Tracker > Battery > Unrestricted**. This prevents Android's Doze mode from killing background receivers.

---

## 🧪 Testing with ADB (Simulating Bank Transactions)

You can simulate bank alerts directly from your computer terminal without spending real money:

### 1. Test SMS Parsing:
```bash
# HDFC Bank Debit SMS simulation
adb emu sms send "VK-HDFCBK" "Your A/C ending 4589 is debited by Rs. 850.00 on 28-OCT-26 at SWIGGY BANGALORE. Avl Bal: Rs. 45,210.00"

# ICICI Credit Card SMS simulation
adb emu sms send "AD-ICICIB" "Dear Customer, your Credit Card xx1024 has been spent for INR 2,499.00 at AMAZON INDIA on 28-OCT-26. Ref: 981248"

# OTP Filtering verification (should NOT be added to transactions)
adb emu sms send "VK-SBIBNK" "482910 is your OTP for transaction of Rs. 500.00 on Card xx9911. Do not share with anyone."
```

### 2. Test Notification Ingestion:
Use Google Pay or PhonePe to send ₹1 to a friend, or trigger a test notification from any installed target banking package. The `BankNotificationListener` will instantly pick it up, categorize it, and refresh the dashboard.
