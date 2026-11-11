package com.expensetracker.autofetch.data.local

import com.expensetracker.autofetch.data.repository.TransactionRepository
import com.expensetracker.autofetch.model.TransactionEntity
import com.expensetracker.autofetch.model.TransactionSource
import com.expensetracker.autofetch.model.TransactionType
import com.expensetracker.autofetch.parser.DeduplicationEngine
import java.text.SimpleDateFormat
import java.util.Locale

object CsvDataImporter {

    const val DEFAULT_CSV = """ID,Timestamp,Description,Amount (INR),Type,Merchant,Category,SubCategory,Account/Card,Source
224,2026-11-14 9:00,,70,DEBIT,BMTC,Travel,Flights & Trains,795,SMS
225,2026-11-13 11:00,,1828,DEBIT,Policybazaar Insurance,Yearly Commitment,Annual,0170,SMS
223,2026-11-13 13:12,Train Ticket to Kuppam,202.7,DEBIT,IRCTC Rail Web,Travel,Flights & Trains,170,SMS
221,2026-11-13 6:48,Leafy,46,DEBIT,Amazon Pay Groceries,Veg,E-Commerce,170,MANUAL
220,2026-11-13 6:48,Milk,26,DEBIT,Amazon Pay Groceries,Dairy,Milk,170,MANUAL
219,2026-11-13 6:48,Amla,36,DEBIT,Amazon Pay Groceries,Veg,E-Commerce,170,MANUAL
218,2026-11-13 6:48,Cucumber,17,DEBIT,Amazon Pay Groceries,Veg,E-Commerce,170,MANUAL
217,2026-11-13 6:48,Carrot,28,DEBIT,Amazon Pay Groceries,Veg,E-Commerce,170,MANUAL
214,2026-11-12 12:03,Rapido Amount from School,56,DEBIT,B S MEENA,Travel,Cabs & Rides,170,SMS
213,2026-11-12 8:37,Water Spray Bottle,226,DEBIT,Flipkart Payments,Home Needs,Water,170,SMS
212,2026-11-12 8:28,Pudina,20,DEBIT,HASIRU MANE,Veg,General,170,SMS
211,2026-11-12 8:15,Fish,276,DEBIT,Pubg Meats,Food,General,170,SMS
210,2026-11-11 21:20,Lipbomb,36,DEBIT,Fresh Signature Bangalore,Personal Care,General,170,MANUAL
209,2026-11-11 21:20,Pulpee Orange,24.5,DEBIT,Fresh Signature Bangalore,Dairy,Milk,170,MANUAL
208,2026-11-11 21:20,Tomato,23.66,DEBIT,Fresh Signature Bangalore,Veg,Vegetables,170,MANUAL
207,2026-11-11 21:20,Palak Muruku,89,DEBIT,Fresh Signature Bangalore,Snacks,General,170,MANUAL
198,2026-11-11 12:20,Rapido Amount from School,56,DEBIT,RAVI,Travel,Cabs & Rides,,SMS
197,2026-11-11 9:28,Gulkand,141,DEBIT,INNOVATIVE RETAIL CONCEPT,Food,General,,MANUAL
196,2026-11-11 9:28,Coconut,49,DEBIT,INNOVATIVE RETAIL CONCEPT,Pooja,General,,MANUAL
195,2026-11-11 9:28,Cucumber,30,DEBIT,INNOVATIVE RETAIL CONCEPT,Veg,General,,MANUAL
181,2026-11-10 19:35,Electricity Bill,1794,DEBIT,Merchant Expense,Monthly Commitment,Electricity,95,SMS
187,2026-11-10 19:13,Glitter Pens,75,DEBIT,AVENUE SUPERMARTS LTD,Stationary,Books & Supplies,,MANUAL
185,2026-11-10 19:13,Pencil Box,99,DEBIT,AVENUE SUPERMARTS LTD,Stationary,General,,MANUAL
184,2026-11-10 19:13,Pickle,55,DEBIT,AVENUE SUPERMARTS LTD,Groceries,General,,MANUAL
183,2026-11-10 19:13,Rajma,95.5,DEBIT,AVENUE SUPERMARTS LTD,Groceries,General,,MANUAL
182,2026-11-10 19:13,Crystal Salt,32,DEBIT,AVENUE SUPERMARTS LTD,Groceries,General,,MANUAL
193,2026-11-10 18:50,Papaya,64,DEBIT,Halli Thota,Fruits,General,,MANUAL
192,2026-11-10 18:50,Coriander,20,DEBIT,Halli Thota,Veg,General,,MANUAL
191,2026-11-10 18:50,Groundnuts,51,DEBIT,Halli Thota,Veg,General,,MANUAL
190,2026-11-10 18:50,Banana,27,DEBIT,Halli Thota,Fruits,Fresh Fruits,,MANUAL
189,2026-11-10 18:50,Flowers,36,DEBIT,Halli Thota,Pooja,Offerings,,MANUAL
188,2026-11-10 18:50,Cluster Beans,60,DEBIT,Halli Thota,Veg,General,,MANUAL
201,2026-11-10 7:30,Cluster Beans,54,DEBIT,amazon pay groceries,Veg,E-Commerce,,MANUAL
200,2026-11-10 7:30,Oil,168,DEBIT,amazon pay groceries,Groceries,E-Commerce,,MANUAL
199,2026-11-10 7:30,Salt,50,DEBIT,amazon pay groceries,Groceries,E-Commerce,,MANUAL
175,2026-11-09 23:02,Dil Pasand,50,DEBIT,ANY TIME BEKARY 01,Snacks,General,,SMS
172,2026-11-09 16:47,Playing time for Lohi,353,DEBIT,WAKU WAKU,Toys,General,,SMS
205,2026-11-09 11:47,Masoor Dal,119,DEBIT,Swiggy Instamart,Groceries,Delivery,1657,MANUAL
204,2026-11-09 11:47,Sweet Potato,20,DEBIT,Swiggy Instamart,Veg,Vegetables,1657,MANUAL
203,2026-11-09 11:47,Bansi Ravva,60,DEBIT,Swiggy Instamart,Groceries,Delivery,1657,MANUAL
202,2026-11-09 11:47,Drumstick,48,DEBIT,Swiggy Instamart,Veg,Delivery,1657,MANUAL
169,2026-11-09 9:15,Rapido to Home,107,DEBIT,Srinivas  V,Travel,Cabs & Rides,,SMS
168,2026-11-09 8:10,Rapido to Sarjapur Signal,76,DEBIT,BMTC,Travel,Cabs & Rides,,SMS
167,2026-11-08 11:33,Chicken Ingredients,95,DEBIT,GOPI  J,Food,General,,SMS
166,2026-11-07 9:31,Movie Tickets,295.58,DEBIT,BOOKMYSHOW10580,Entertainment,Movies & Events,1251,SMS
165,2026-11-07 8:28,E Invest Plus Combo,2719,DEBIT,Manual Expense,Monthly Commitment,General,,MANUAL
164,2026-11-07 8:27,Guaranteed Savings Investment,2281,DEBIT,Manual Expense,Monthly Commitment,General,,MANUAL
162,2026-11-07 7:50,Bla Bla to Native,310,DEBIT,9215676766,Travel,General,795,SMS
159,2026-11-07 5:28,Bus Fare to KR Puram,10,DEBIT,BMTC,Travel,Flights & Trains,,SMS
158,2026-11-07 4:52,Bus Fare to Tin Factory,45,DEBIT,9215676766,Travel,Flights & Trains,795,SMS
156,2026-11-07 4:50,Rapido to Sarjapur Signal,148,DEBIT,9215676766,Travel,Cabs & Rides,795,SMS
155,2026-11-06 23:12,Gas Lighter Refill,240,DEBIT,MARKETPLA credited.,Home Needs,Gas,795,SMS
153,2026-11-06 17:34,Eyebrows,50,DEBIT,NATURE S BEAUTY SALON,Personal Care,Grooming,,SMS
151,2026-11-06 17:15,Brake Lever Fitting,550,DEBIT,9215676766,Vehicle,General,795,SMS
150,2026-11-06 15:27,Pizza,427.35,DEBIT,9215676766,Snacks,Restaurants,795,SMS
148,2026-11-06 12:06,Rapido Amount from School,56,DEBIT,NAVEEN S,Travel,Cabs & Rides,,SMS
147,2026-11-06 7:38,Painting Brush,99,DEBIT,9215676766,Stationary,General,795,MANUAL
146,2026-11-06 7:38,Jacket for Loki,594,DEBIT,9215676766,Personal Care,General,795,MANUAL
145,2026-11-06 7:38,Checks Ruled Notebook,221,DEBIT,9215676766,Stationary,Books & Supplies,795,MANUAL
141,2026-11-05 21:00,Curd,16,DEBIT,Amazon Pay Groceries,Dairy,Milk,,MANUAL
140,2026-11-05 21:00,Beans,29,DEBIT,Amazon Pay Groceries,Veg,E-Commerce,,MANUAL
139,2026-11-05 21:00,Carrot,30,DEBIT,Amazon Pay Groceries,Veg,E-Commerce,,MANUAL
138,2026-11-05 21:00,Cool drink,20,DEBIT,Amazon Pay Groceries,Dairy,E-Commerce,,MANUAL
137,2026-11-05 21:00,Pudina,13,DEBIT,Amazon Pay Groceries,Veg,E-Commerce,,MANUAL
134,2026-11-05 19:52,Chain Tight,50,DEBIT,SALMA,Vehicle,General,,SMS
132,2026-11-05 17:43,Gas Cylinder,1000,DEBIT,9036857542ptyes,Home Needs,Gas,,SMS
129,2026-11-05 14:35,Chikki,10,DEBIT,New store,Groceries,Supermarket,,SMS
126,2026-11-05 13:00,Podupu Amount,8000,DEBIT,9215676766,Monthly Commitment,General,795,SMS
125,2026-11-05 12:09,Rapido Amount from School,58,DEBIT,Subhash  S,Travel,Cabs & Rides,,SMS
124,2026-11-05 11:31,Chicken,285,DEBIT,Manual Expense,Food,General,,MANUAL
123,2026-11-05 11:09,Garbage Vehicle,60,DEBIT,LOKAPPA,Monthly Commitment,General,,SMS
122,2026-11-05 6:34,Lemon,17,DEBIT,Amazon Pay Groceries,Veg,E-Commerce,,MANUAL
121,2026-11-05 6:34,Tomato,21,DEBIT,Amazon Pay Groceries,Veg,Vegetables,,MANUAL
120,2026-11-05 6:34,Wheat Flour,130,DEBIT,Amazon Pay Groceries,Groceries,E-Commerce,,MANUAL
118,2026-11-04 18:39,Pineapple,113,DEBIT,Green Leaf fruits and veg,Fruits,Fresh Fruits,,SMS
117,2026-11-04 15:03,Tution Fee for Lohi,700,DEBIT,R  Banushree,Stationary,General,,SMS
116,2026-11-04 14:34,Popcorn Masala,138,DEBIT,9215676766,Groceries,General,795,MANUAL
115,2026-11-04 14:34,Kurta,358,DEBIT,9215676766,Personal Care,General,795,MANUAL
109,2026-11-04 12:07,Rapido Amount from School,60,DEBIT,SOMU,Travel,Cabs & Rides,,SMS
108,2026-11-04 9:50,Cycle Installation,99,DEBIT,Jeeves Protection Plans,Vehicle,General,,SMS
107,2026-11-04 6:49,Tomato,44,DEBIT,Amazon Pay Groceries,Veg,Vegetables,,MANUAL
104,2026-11-04 6:49,Potato,8,DEBIT,Amazon Pay Groceries,Veg,Vegetables,,MANUAL
106,2026-11-04 6:49,Pudina (Refund: Pudina),0.001,DEBIT,Amazon Pay Groceries,Veg,E-Commerce,,MANUAL
105,2026-11-04 6:49,Coriander,22,DEBIT,Amazon Pay Groceries,Veg,E-Commerce,,MANUAL
103,2026-11-04 6:49,Detergent Bar,110,DEBIT,Amazon Pay Groceries,Home Needs,E-Commerce,,MANUAL
101,2026-11-03 20:44,Onion,115,DEBIT,FLIPKART PAYMENTS,Veg,Vegetables,,MANUAL
100,2026-11-03 20:44,Cloves,78,DEBIT,FLIPKART PAYMENTS,Groceries,E-Commerce,,MANUAL
97,2026-11-03 15:22,SD Card for Thyaga Frnd,3539,DEBIT,FLIPKART1278032 03M,Bill Payment,General,1251,SMS
96,2026-11-03 15:12,(Refund: Cancelled),0.001,DEBIT,FLIPKART1278032 03M,Veg,General,1251,SMS
95,2026-11-03 12:05,Rapido Amount from School,56,DEBIT,CHIDANANDA SHARANAGOUDA B,Travel,Cabs & Rides,,SMS
92,2026-11-03 8:55,Retirement Savings (Bajaj),2572,DEBIT,Merchant Expense,Monthly Commitment,General,,SMS
94,2026-11-02 21:08,Gel Pens,86,DEBIT,Amazon Pay Groceries,Stationary,Books & Supplies,,MANUAL
93,2026-11-02 21:08,Dry Dates,311,DEBIT,Amazon Pay Groceries,Dry Fruits,E-Commerce,,MANUAL
88,2026-11-02 19:32,Amla,11.2,DEBIT,HALLI THOTA,Veg,General,,MANUAL
87,2026-11-02 19:32,Banana,22.54,DEBIT,HALLI THOTA,Fruits,Fresh Fruits,,MANUAL
86,2026-11-02 19:32,Papaya,40.2,DEBIT,HALLI THOTA,Fruits,General,,MANUAL
85,2026-11-02 19:32,Pomegranate,159.9,DEBIT,HALLI THOTA,Fruits,General,,MANUAL
79,2026-11-02 14:28,Apple,122,DEBIT,Zepto,Fruits,Fresh Fruits,,MANUAL
81,2026-11-02 14:28,Coriander,24,DEBIT,Zepto,Veg,Online Delivery,,MANUAL
80,2026-11-02 14:28,Type C Cable,76,DEBIT,Zepto,Home Needs,Online Delivery,,MANUAL
78,2026-11-02 12:32,Probiotics,687.48,DEBIT,CRED Club,Medical,General,,MANUAL
77,2026-11-02 12:32,Zync Syrup,130,DEBIT,CRED Club,Medical,General,,MANUAL
76,2026-11-02 12:08,Rapido Amount from School,58,DEBIT,D  Shaila,Travel,Cabs & Rides,,SMS
75,2026-11-02 11:14,Mobile for Balaji,12164,DEBIT,FlipkartInterne.,Bill Payment,General,7007,SMS
71,2026-11-02 8:16,Radish,30,DEBIT,Green Leaf fruits and veg,Veg,Fresh Fruits,,SMS
68,2026-11-02 2:21,Praki Loan EMI,42725,DEBIT,Merchant Expense,Monthly Commitment,General,170,SMS
65,2026-11-01 23:40,Credit Card Bill Payment,564,DEBIT,Credit Card Bill Payment,Bill Payment,General,,SMS
64,2026-11-01 23:34,Rent,20000,DEBIT,K PARIMALA,Monthly Commitment,Rent & Regular,,SMS
83,2026-11-01 17:49,Fan Blade Covers,137,DEBIT,Flipkart,Home Needs,E-Commerce,,MANUAL
82,2026-11-01 17:49,Scooter Chain Cover,931,DEBIT,Flipkart,Vehicle,E-Commerce,,MANUAL
62,2026-11-01 17:05,Scooter Wash,150,DEBIT,AVON CAR SPA,Personal Care,Grooming,,SMS
61,2026-11-01 12:57,Axis Finance EMI,35186,DEBIT,Merchant Expense,Monthly Commitment,General,170,SMS
60,2026-11-01 11:12,Snacks at Movie,130,DEBIT,VIJAY ENTERPRISES,Snacks,Sweets,,SMS
58,2026-11-01 10:01,Parking at Theatre,10,DEBIT,VIJAY KUMAR,Vehicle,Parking,,SMS
56,2026-11-01 8:49,Body Scrub for Lohi,211,DEBIT,Amazon Pay Groceries,Personal Care,E-Commerce,,SMS
54,2026-11-01 7:06,Chicken,320,DEBIT,MUNIRAJU R,Food,General,,SMS"""

    fun parseCsv(csvText: String): List<TransactionEntity> {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd H:mm", Locale.getDefault())
        val lines = csvText.trim().lines()
        if (lines.isEmpty()) return emptyList()
        val result = mutableListOf<TransactionEntity>()

        for (line in lines.drop(1)) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val tokens = splitCsvLine(trimmed)
            if (tokens.size < 10) continue
            val id = tokens[0].toLongOrNull() ?: 0L
            val timestampStr = tokens[1]
            val timestamp = try {
                dateFormat.parse(timestampStr)?.time ?: System.currentTimeMillis()
            } catch (_: Exception) {
                System.currentTimeMillis()
            }
            val description = tokens[2]
            val amount = tokens[3].toDoubleOrNull() ?: 0.0
            val type = try {
                TransactionType.valueOf(tokens[4].uppercase().trim())
            } catch (_: Exception) {
                TransactionType.DEBIT
            }
            val merchant = tokens[5]
            var category = tokens[6].trim()
            if (category.equals("Dry Frits", ignoreCase = true)) {
                category = "Dry Fruits"
            }
            val subCategory = tokens[7].trim().ifBlank { "General" }
            val accountOrCard = tokens[8].trim().ifBlank { null }
            val source = try {
                TransactionSource.valueOf(tokens[9].uppercase().trim())
            } catch (_: Exception) {
                TransactionSource.SMS
            }
            val dedupHash = DeduplicationEngine.generateHash(amount, accountOrCard, timestamp)

            result.add(
                TransactionEntity(
                    id = id,
                    amount = amount,
                    currency = "INR",
                    merchant = merchant,
                    category = category,
                    subCategory = subCategory,
                    description = description,
                    accountOrCard = accountOrCard,
                    type = type,
                    source = source,
                    rawText = "CSV: $description",
                    timestamp = timestamp,
                    dedupHash = dedupHash
                )
            )
        }
        return result
    }

    private fun splitCsvLine(line: String): List<String> {
        val tokens = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (c in line) {
            when {
                c == '\"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> {
                    tokens.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(c)
            }
        }
        tokens.add(sb.toString().trim())
        return tokens
    }

    suspend fun syncDefaultCsv(repository: TransactionRepository) {
        val parsedList = parseCsv(DEFAULT_CSV)
        val existingList = repository.getAllTransactionsList()

        for (item in parsedList) {
            val match = existingList.firstOrNull { it.id == item.id }
                ?: existingList.firstOrNull {
                    Math.abs(it.timestamp - item.timestamp) <= 180000 && Math.abs(it.amount - item.amount) < 0.01
                }
                ?: existingList.firstOrNull {
                    it.dedupHash == item.dedupHash
                }
                ?: existingList.firstOrNull {
                    Math.abs(it.amount - item.amount) < 0.01 && it.merchant.equals(item.merchant, ignoreCase = true)
                }

            if (match != null) {
                val updated = match.copy(
                    description = item.description,
                    amount = item.amount,
                    merchant = item.merchant,
                    category = item.category,
                    subCategory = item.subCategory,
                    accountOrCard = item.accountOrCard,
                    type = item.type,
                    source = item.source,
                    timestamp = item.timestamp
                )
                repository.updateTransaction(updated)
            } else {
                repository.insertTransaction(item.copy(id = 0))
            }
        }
    }

    suspend fun restoreCleanDatabase(repository: TransactionRepository) {
        val parsedList = parseCsv(DEFAULT_CSV)
        repository.deleteAllTransactions()
        for (item in parsedList) {
            repository.insertTransaction(item)
        }
    }
}
