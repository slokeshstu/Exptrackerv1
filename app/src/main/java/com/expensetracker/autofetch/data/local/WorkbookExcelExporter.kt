package com.expensetracker.autofetch.data.local

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.expensetracker.autofetch.domain.DebtCalculator
import com.expensetracker.autofetch.model.EpisodeWithDetails
import com.expensetracker.autofetch.model.ExpenseSplitEntity
import com.expensetracker.autofetch.model.GroupEntity
import com.expensetracker.autofetch.model.KhataEntryType
import com.expensetracker.autofetch.model.MemberEntity
import com.expensetracker.autofetch.model.PatientProfile
import com.expensetracker.autofetch.model.SettlementEntity
import com.expensetracker.autofetch.model.SplitExpenseEntity
import com.expensetracker.autofetch.model.TaskEntity
import com.expensetracker.autofetch.model.TransactionEntity
import com.expensetracker.autofetch.model.calculateAgeLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ExportedWorkbookResult(
    val cacheFile: File,
    val fileName: String,
    val savedToDownloads: Boolean,
    val downloadsLocationNote: String,
    val attachedBillFiles: List<File> = emptyList()
)

object WorkbookExcelExporter {

    private sealed interface CellVal {
        data class Text(val value: String, val bold: Boolean = false) : CellVal
        data class Num(val value: Double, val bold: Boolean = false) : CellVal
    }

    private data class SheetSpec(
        val name: String,
        val rows: List<List<CellVal>>,
        val colWidths: List<Int>
    )

    suspend fun exportAllDataWorkbook(
        context: Context,
        database: AppDatabase,
        saveCopyToDownloads: Boolean
    ): ExportedWorkbookResult = withContext(Dispatchers.IO) {
        val dateTimeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val dateOnlyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val now = System.currentTimeMillis()

        // 1. Fetch Expenses
        val transactions: List<TransactionEntity> = database.transactionDao().getAllTransactionsList()

        // 2. Fetch Tasks
        val tasks: List<TaskEntity> = database.taskDao().getAllTasks().first()

        // 3. Fetch Splitwise
        val splitDao = database.splitwiseDao()
        val groups: List<GroupEntity> = splitDao.getAllGroups().first()
        val members: List<MemberEntity> = splitDao.getAllMembers().first()
        val splitExpenses: List<SplitExpenseEntity> = splitDao.getAllExpenses().first()
        val settlements: List<SettlementEntity> = splitDao.getAllSettlements().first()
        val splitsMap = mutableMapOf<Long, List<ExpenseSplitEntity>>()
        for (exp in splitExpenses) {
            splitsMap[exp.id] = splitDao.getSplitsForExpense(exp.id)
        }

        // 4. Fetch Health
        val medicalDao = database.medicalDao()
        val patients: List<PatientProfile> = medicalDao.getAllPatients().first()
        val episodes: List<EpisodeWithDetails> = medicalDao.getAllEpisodesWithDetails().first()

        // 5. Fetch Khatabook
        val khatabookDao = database.khatabookDao()
        val khataCustomers = khatabookDao.getAllCustomersList()
        val khataEntries = khatabookDao.getAllEntriesList()

        // 6. Fetch Notes
        val notes = database.noteDao().getAllNotesList()

        // Build Sheet 1: Expenses
        val expenseRows = mutableListOf<List<CellVal>>()
        expenseRows += headerRow(
            "ID", "Date & Time", "Description", "Amount (INR)", "Type",
            "Merchant", "Category", "Account / Card", "Source", "Raw Alert"
        )
        for (tx in transactions) {
            expenseRows += listOf(
                CellVal.Num(tx.id.toDouble()),
                CellVal.Text(dateTimeFmt.format(Date(tx.timestamp))),
                CellVal.Text(tx.description),
                CellVal.Num(tx.amount),
                CellVal.Text(tx.type.name),
                CellVal.Text(tx.merchant),
                CellVal.Text(tx.category),
                CellVal.Text(tx.accountOrCard ?: ""),
                CellVal.Text(tx.source.name),
                CellVal.Text(tx.rawText)
            )
        }

        // Build Sheet 2: Tasks
        val taskRows = mutableListOf<List<CellVal>>()
        taskRows += headerRow(
            "ID", "Title", "Description", "Due Date & Time",
            "Priority", "Recurrence", "Status"
        )
        for (task in tasks) {
            val status = when {
                task.isCompleted -> "Completed"
                task.dueDateTime < now -> "Overdue"
                else -> "Upcoming"
            }
            taskRows += listOf(
                CellVal.Num(task.id.toDouble()),
                CellVal.Text(task.title),
                CellVal.Text(task.description),
                CellVal.Text(dateTimeFmt.format(Date(task.dueDateTime))),
                CellVal.Text(task.priority),
                CellVal.Text(task.recurrence),
                CellVal.Text(status)
            )
        }

        // Build Sheet 3: Splitwise
        val memberById = members.associateBy { it.id }
        val groupById = groups.associateBy { it.id }
        val netBalances = DebtCalculator.computeNetBalances(members, splitExpenses, splitsMap, settlements)

        val splitRows = mutableListOf<List<CellVal>>()
        splitRows += listOf(CellVal.Text("NET BALANCES", bold = true))
        splitRows += headerRow("Member ID", "Name", "Email", "Phone", "Net Balance (INR)", "Summary")
        for (m in members) {
            val bal = netBalances[m.id] ?: 0.0
            val summary = when {
                bal > 0.01 -> "Owed ₹${formatNum(bal)}"
                bal < -0.01 -> "Owes ₹${formatNum(-bal)}"
                else -> "Settled"
            }
            splitRows += listOf(
                CellVal.Num(m.id.toDouble()),
                CellVal.Text(m.name),
                CellVal.Text(m.email),
                CellVal.Text(m.phoneNumber),
                CellVal.Num(bal),
                CellVal.Text(summary)
            )
        }

        splitRows.add(emptyList())
        splitRows += listOf(CellVal.Text("GROUPS", bold = true))
        splitRows += headerRow("Group ID", "Group Name", "Description", "Created At")
        for (g in groups) {
            splitRows += listOf(
                CellVal.Num(g.id.toDouble()),
                CellVal.Text(g.name),
                CellVal.Text(g.description),
                CellVal.Text(dateTimeFmt.format(Date(g.createdAt)))
            )
        }

        splitRows.add(emptyList())
        splitRows += listOf(CellVal.Text("SPLIT EXPENSES", bold = true))
        splitRows += headerRow(
            "Expense ID", "Date & Time", "Group", "Title",
            "Amount (INR)", "Paid By", "Split Type", "Split Details"
        )
        for (exp in splitExpenses) {
            val groupName = exp.groupId?.let { groupById[it]?.name } ?: "Non-Group"
            val payerName = memberById[exp.paidByMemberId]?.name ?: "Member #${exp.paidByMemberId}"
            val splitDesc = (splitsMap[exp.id] ?: emptyList()).joinToString("; ") { sp ->
                val name = memberById[sp.memberId]?.name ?: "#${sp.memberId}"
                "$name: ${formatNum(sp.amountOwed)}"
            }
            splitRows += listOf(
                CellVal.Num(exp.id.toDouble()),
                CellVal.Text(dateTimeFmt.format(Date(exp.date))),
                CellVal.Text(groupName),
                CellVal.Text(exp.title),
                CellVal.Num(exp.amount),
                CellVal.Text(payerName),
                CellVal.Text(exp.splitType),
                CellVal.Text(splitDesc)
            )
        }

        splitRows.add(emptyList())
        splitRows += listOf(CellVal.Text("SETTLEMENTS", bold = true))
        splitRows += headerRow("Settlement ID", "Date & Time", "Group", "Payer", "Payee", "Amount (INR)")
        for (s in settlements) {
            val groupName = s.groupId?.let { groupById[it]?.name } ?: "Non-Group"
            val payer = memberById[s.payerMemberId]?.name ?: "#${s.payerMemberId}"
            val payee = memberById[s.payeeMemberId]?.name ?: "#${s.payeeMemberId}"
            splitRows += listOf(
                CellVal.Num(s.id.toDouble()),
                CellVal.Text(dateTimeFmt.format(Date(s.date))),
                CellVal.Text(groupName),
                CellVal.Text(payer),
                CellVal.Text(payee),
                CellVal.Num(s.amount)
            )
        }

        // Build Sheet 4: Health
        val patientById = patients.associateBy { it.patientId }
        val healthRows = mutableListOf<List<CellVal>>()

        healthRows += listOf(CellVal.Text("PATIENT PROFILES", bold = true))
        healthRows += headerRow("Patient ID", "Name", "Relation", "DOB", "Age", "Created At")
        for (p in patients) {
            healthRows += listOf(
                CellVal.Num(p.patientId.toDouble()),
                CellVal.Text(p.name),
                CellVal.Text(p.relation),
                CellVal.Text(p.dobTimestamp?.let { dateOnlyFmt.format(Date(it)) } ?: ""),
                CellVal.Text(calculateAgeLabel(p.dobTimestamp, p.ageText)),
                CellVal.Text(dateTimeFmt.format(Date(p.createdAt)))
            )
        }

        healthRows.add(emptyList())
        healthRows += listOf(CellVal.Text("ILLNESS EPISODES", bold = true))
        healthRows += headerRow(
            "Episode ID", "Patient", "Title", "Symptoms", "Start Date & Time",
            "Recovered Date & Time", "Status", "Hospital Visited", "Hospital / Clinic",
            "Doctor", "Height (cm)", "Weight (kg)"
        )
        for (epWrap in episodes) {
            val ep = epWrap.episode
            val patientName = patientById[ep.patientId]?.name ?: "Default Profile"
            healthRows += listOf(
                CellVal.Num(ep.episodeId.toDouble()),
                CellVal.Text(patientName),
                CellVal.Text(ep.title),
                CellVal.Text(ep.symptoms),
                CellVal.Text(dateTimeFmt.format(Date(ep.startDate))),
                CellVal.Text(ep.endDate?.let { dateTimeFmt.format(Date(it)) } ?: ""),
                CellVal.Text(if (ep.endDate == null) "Active" else "Recovered"),
                CellVal.Text(if (ep.hospitalVisited) "Yes" else "No"),
                CellVal.Text(ep.hospitalName ?: ""),
                CellVal.Text(ep.doctorName ?: ""),
                ep.heightCm?.let { CellVal.Num(it) } ?: CellVal.Text(""),
                ep.weightKg?.let { CellVal.Num(it) } ?: CellVal.Text("")
            )
        }

        healthRows.add(emptyList())
        healthRows += listOf(CellVal.Text("SEVERITY STAGES", bold = true))
        healthRows += headerRow(
            "Stage ID", "Episode ID", "Patient", "Illness",
            "Severity", "From Date & Time", "To Date & Time", "Remarks"
        )
        for (epWrap in episodes) {
            val ep = epWrap.episode
            val patientName = patientById[ep.patientId]?.name ?: "Default Profile"
            for (st in epWrap.stages.sortedBy { it.fromTimestamp }) {
                healthRows += listOf(
                    CellVal.Num(st.stageId.toDouble()),
                    CellVal.Num(st.episodeId.toDouble()),
                    CellVal.Text(patientName),
                    CellVal.Text(ep.title),
                    CellVal.Text(st.stage.label),
                    CellVal.Text(dateTimeFmt.format(Date(st.fromTimestamp))),
                    CellVal.Text(st.toTimestamp?.let { dateTimeFmt.format(Date(it)) } ?: "Ongoing"),
                    CellVal.Text(st.remarks ?: "")
                )
            }
        }

        healthRows.add(emptyList())
        healthRows += listOf(CellVal.Text("MEDICATIONS", bold = true))
        healthRows += headerRow(
            "Med ID", "Episode ID", "Patient", "Illness", "Medicine Name",
            "Form", "Dosage", "Frequency", "Timing", "Days", "Start Date", "End Date"
        )
        for (epWrap in episodes) {
            val ep = epWrap.episode
            val patientName = patientById[ep.patientId]?.name ?: "Default Profile"
            for (med in epWrap.medications) {
                healthRows += listOf(
                    CellVal.Num(med.medId.toDouble()),
                    CellVal.Num(med.episodeId.toDouble()),
                    CellVal.Text(patientName),
                    CellVal.Text(ep.title),
                    CellVal.Text(med.medicineName),
                    CellVal.Text(med.form.label),
                    CellVal.Text(med.dosageAmount),
                    CellVal.Text(med.frequency),
                    CellVal.Text(med.timingInstruction),
                    CellVal.Num(med.durationDays.toDouble()),
                    CellVal.Text(dateTimeFmt.format(Date(med.startDate))),
                    CellVal.Text(dateTimeFmt.format(Date(med.endDate)))
                )
            }
        }

        // Build Sheet 5: Khatabook
        val khataCustomerById = khataCustomers.associateBy { it.id }
        val khataEntriesByCustomer = khataEntries.groupBy { it.customerId }
        val khataRows = mutableListOf<List<CellVal>>()
        khataRows += listOf(CellVal.Text("PARTY SUMMARY", bold = true))
        khataRows += headerRow(
            "Party ID", "Name", "Phone", "Type",
            "Total You Gave (INR)", "Total You Got (INR)", "Net Balance (INR)", "Status", "Notes"
        )
        for (cust in khataCustomers) {
            val custEntries = khataEntriesByCustomer[cust.id].orEmpty()
            val gave = custEntries.filter { it.type == KhataEntryType.GAVE }.sumOf { it.amount }
            val got = custEntries.filter { it.type == KhataEntryType.GOT }.sumOf { it.amount }
            val net = gave - got
            val status = when {
                net > 0.01 -> "You will get"
                net < -0.01 -> "You will give"
                else -> "Settled"
            }
            khataRows += listOf(
                CellVal.Num(cust.id.toDouble()),
                CellVal.Text(cust.name),
                CellVal.Text(cust.phoneNumber),
                CellVal.Text(cust.partyType.label),
                CellVal.Num(gave),
                CellVal.Num(got),
                CellVal.Num(kotlin.math.abs(net)),
                CellVal.Text(status),
                CellVal.Text(cust.notes)
            )
        }

        khataRows.add(emptyList())
        khataRows += listOf(CellVal.Text("LEDGER ENTRIES", bold = true))
        khataRows += headerRow(
            "Entry ID", "Party", "Date & Time", "Type", "Amount (INR)", "Bill Attached", "Bill File", "Note"
        )
        val attachedBills = mutableListOf<File>()
        for (entry in khataEntries) {
            val partyName = khataCustomerById[entry.customerId]?.name ?: "Party #${entry.customerId}"
            val billFile = KhataBillAttachmentHelper.resolveBillFile(entry.billUri)
            if (billFile != null) {
                attachedBills += billFile
            }
            khataRows += listOf(
                CellVal.Num(entry.id.toDouble()),
                CellVal.Text(partyName),
                CellVal.Text(dateTimeFmt.format(Date(entry.timestamp))),
                CellVal.Text(entry.type.label),
                CellVal.Num(entry.amount),
                CellVal.Text(if (billFile != null) "Yes" else "No"),
                CellVal.Text(billFile?.name ?: ""),
                CellVal.Text(entry.note)
            )
        }

        // Build Sheet 6: Notes
        val noteRows = mutableListOf<List<CellVal>>()
        noteRows += headerRow(
            "ID", "Title", "Type", "Pinned", "Labels", "Content", "Created At", "Updated At"
        )
        for (note in notes) {
            noteRows += listOf(
                CellVal.Num(note.id.toDouble()),
                CellVal.Text(note.title),
                CellVal.Text(if (note.isChecklist) "Checklist" else "Note"),
                CellVal.Text(if (note.isPinned) "Yes" else "No"),
                CellVal.Text(note.labels),
                CellVal.Text(note.content),
                CellVal.Text(dateTimeFmt.format(Date(note.createdAt))),
                CellVal.Text(dateTimeFmt.format(Date(note.updatedAt)))
            )
        }

        val sheets = listOf(
            SheetSpec("Expenses", expenseRows, listOf(8, 22, 26, 15, 10, 22, 18, 16, 12, 40)),
            SheetSpec("Tasks", taskRows, listOf(8, 26, 32, 22, 12, 14, 14)),
            SheetSpec("Splitwise", splitRows, listOf(12, 22, 20, 22, 16, 18, 14, 34)),
            SheetSpec("Health", healthRows, listOf(12, 18, 22, 26, 22, 22, 14, 16, 24, 20, 14, 14)),
            SheetSpec("Cashflow", khataRows, listOf(10, 24, 22, 16, 18, 16, 28, 30)),
            SheetSpec("Notes", noteRows, listOf(8, 26, 12, 10, 20, 44, 22, 22))
        )

        val xlsxBytes = buildXlsxBytes(sheets)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val fileName = "HandyBook_AllData_$stamp.xlsx"
        val cacheFile = File(context.cacheDir, fileName)
        cacheFile.writeBytes(xlsxBytes)

        var savedToDownloads = false
        var downloadsNote = ""
        if (saveCopyToDownloads) {
            val saved = saveToDownloadsFolder(context, fileName, xlsxBytes)
            savedToDownloads = saved.first
            downloadsNote = saved.second
        }

        ExportedWorkbookResult(
            cacheFile = cacheFile,
            fileName = fileName,
            savedToDownloads = savedToDownloads,
            downloadsLocationNote = downloadsNote,
            attachedBillFiles = attachedBills.distinctBy { it.absolutePath }
        )
    }

    private fun headerRow(vararg titles: String): List<CellVal> =
        titles.map { CellVal.Text(it, bold = true) }

    private fun formatNum(value: Double): String =
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')

    private fun saveToDownloadsFolder(
        context: Context,
        fileName: String,
        bytes: ByteArray
    ): Pair<Boolean, String> {
        return try {
            val mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    true to "Downloads/$fileName"
                } else {
                    false to ""
                }
            } else {
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!dir.exists()) dir.mkdirs()
                val outFile = File(dir, fileName)
                outFile.writeBytes(bytes)
                true to outFile.absolutePath
            }
        } catch (_: Exception) {
            false to ""
        }
    }

    private fun buildXlsxBytes(sheets: List<SheetSpec>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", buildContentTypesXml(sheets.size))
            writeZipEntry(zip, "_rels/.rels", buildRootRelsXml())
            writeZipEntry(zip, "xl/workbook.xml", buildWorkbookXml(sheets))
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(sheets.size))
            writeZipEntry(zip, "xl/styles.xml", buildStylesXml())
            sheets.forEachIndexed { index, sheet ->
                writeZipEntry(zip, "xl/worksheets/sheet${index + 1}.xml", buildWorksheetXml(sheet))
            }
        }
        return baos.toByteArray()
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()
    }

    private fun buildContentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("""</Types>""")
    }

    private fun buildRootRelsXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private fun buildWorkbookXml(sheets: List<SheetSpec>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("""<sheets>""")
        sheets.forEachIndexed { index, sheet ->
            val safeName = escapeXml(sheet.name)
            append("""<sheet name="$safeName" sheetId="${index + 1}" r:id="rId${index + 1}"/>""")
        }
        append("""</sheets>""")
        append("""</workbook>""")
    }

    private fun buildWorkbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("""</Relationships>""")
    }

    private fun buildStylesXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<fonts count="2">""" +
            """<font><sz val="11"/><name val="Calibri"/></font>""" +
            """<font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>""" +
            """</fonts>""" +
            """<fills count="3">""" +
            """<fill><patternFill patternType="none"/></fill>""" +
            """<fill><patternFill patternType="gray125"/></fill>""" +
            """<fill><patternFill patternType="solid"><fgColor rgb="FF4F46E5"/></patternFill></fill>""" +
            """</fills>""" +
            """<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="2">""" +
            """<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>""" +
            """<xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>""" +
            """</cellXfs>""" +
            """</styleSheet>"""

    private fun buildWorksheetXml(sheet: SheetSpec): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        if (sheet.colWidths.isNotEmpty()) {
            append("""<cols>""")
            sheet.colWidths.forEachIndexed { idx, width ->
                append("""<col min="${idx + 1}" max="${idx + 1}" width="$width" customWidth="1"/>""")
            }
            append("""</cols>""")
        }
        append("""<sheetData>""")
        sheet.rows.forEachIndexed { rowIndex, rowCells ->
            val rNum = rowIndex + 1
            if (rowCells.isEmpty()) {
                append("""<row r="$rNum"/>""")
            } else {
                append("""<row r="$rNum">""")
                rowCells.forEachIndexed { colIndex, cell ->
                    val ref = "${colIndexToLetters(colIndex)}$rNum"
                    when (cell) {
                        is CellVal.Num -> {
                            val styleAttr = if (cell.bold) """ s="1"""" else ""
                            val numStr = if (cell.value.isFinite()) {
                                if (cell.value % 1.0 == 0.0) cell.value.toLong().toString() else cell.value.toString()
                            } else {
                                "0"
                            }
                            append("""<c r="$ref" t="n"$styleAttr><v>$numStr</v></c>""")
                        }
                        is CellVal.Text -> {
                            val styleAttr = if (cell.bold) """ s="1"""" else ""
                            val escaped = escapeXml(cell.value)
                            append("""<c r="$ref" t="inlineStr"$styleAttr><is><t xml:space="preserve">$escaped</t></is></c>""")
                        }
                    }
                }
                append("""</row>""")
            }
        }
        append("""</sheetData>""")
        append("""</worksheet>""")
    }

    private fun colIndexToLetters(index: Int): String {
        val sb = StringBuilder()
        var n = index
        while (n >= 0) {
            sb.append(('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> {
                    val code = ch.code
                    if (code == 0x9 || code == 0xA || code == 0xD || code >= 0x20) {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }
}
