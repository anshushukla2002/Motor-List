package com.hl.motorlist

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.gson.Gson
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.regex.Pattern
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

class MainActivity : AppCompatActivity() {

    private val FILE_NAME = "motor_list_data.json"
    private lateinit var motorAdapter: MotorAdapter
    private val fullMotorList = mutableListOf<Motor>()
    private val filteredList = mutableListOf<Motor>()
    private var isAdmin = false
    private var secureKey: String? = null // Store the key dynamically

    // Filter UI
    private lateinit var spinner1: Spinner
    private lateinit var et1: EditText
    private lateinit var row2: LinearLayout
    private lateinit var spinner2: Spinner
    private lateinit var et2: EditText
    private lateinit var row3: LinearLayout
    private lateinit var spinner3: Spinner
    private lateinit var et3: EditText
    private lateinit var btnAddFilter: ImageButton
    private lateinit var tvResultCount: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)

        isAdmin = intent.getBooleanExtra("IS_ADMIN", false)
        secureKey = intent.getStringExtra("SECURE_KEY") // Retrieve key from Login

        val fab = findViewById<FloatingActionButton>(R.id.fabAddMotor)
        fab.visibility = if (isAdmin) View.VISIBLE else View.GONE

        val rvMotorList = findViewById<RecyclerView>(R.id.rvMotorList)
        motorAdapter = MotorAdapter(filteredList)
        rvMotorList.layoutManager = LinearLayoutManager(this)
        rvMotorList.adapter = motorAdapter

        // Bind UI Views
        tvResultCount = findViewById(R.id.tvResultCount)
        btnAddFilter = findViewById(R.id.btnAddFilter)
        spinner1 = findViewById(R.id.spinnerSearchColumn)
        et1 = findViewById(R.id.etSearch)
        row2 = findViewById(R.id.rowFilter2)
        spinner2 = findViewById(R.id.spinnerSearch2)
        et2 = findViewById(R.id.etSearch2)
        row3 = findViewById(R.id.rowFilter3)
        spinner3 = findViewById(R.id.spinnerSearch3)
        et3 = findViewById(R.id.etSearch3)

        if (isAdmin) {
            btnAddFilter.visibility = View.VISIBLE
            btnAddFilter.setOnClickListener {
                if (row2.visibility == View.GONE) {
                    row2.visibility = View.VISIBLE
                    Toast.makeText(this, "Filter 2 Added", Toast.LENGTH_SHORT).show()
                } else if (row3.visibility == View.GONE) {
                    row3.visibility = View.VISIBLE
                    Toast.makeText(this, "Filter 3 Added (Max)", Toast.LENGTH_SHORT).show()
                    btnAddFilter.visibility = View.GONE
                }
            }
        }

        motorAdapter.setMotorEventListener(object : MotorAdapter.MotorEventListener {
            override fun onMotorDeleted(position: Int) {
                if (isAdmin) {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Delete Entry")
                        .setMessage("Are you sure you want to delete this motor?")
                        .setPositiveButton("Delete") { _, _ ->
                            fullMotorList.remove(filteredList[position])
                            rewriteEntireDataFile()
                            triggerFilter()
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                }
            }
            override fun onMotorClicked(motor: Motor) {
                showMotorDetailsDialog(motor)
            }
        })

        setupSearchAndFilter()
        fullMotorList.clear()
        loadData()

        fab.setOnClickListener {
            val nextSN = (fullMotorList.mapNotNull { it.sn.toIntOrNull() }.maxOrNull() ?: 0) + 1
            showMotorForm(null, nextSN.toString())
        }
    }

    private fun setupSearchAndFilter() {
        val columns = listOf(
            "All Columns", "S.N.", "Tag No", "Description", "KW", "Make",
            "Section", "Sub-section", "Mode", "Cable Spec", "Point",
            "Mounting", "Speed", "Frame", "Bearing DE", "Bearing NDE",
            "Voltage", "Current"
        )
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, columns)
        spinner1.adapter = adapter; spinner2.adapter = adapter; spinner3.adapter = adapter

        val commonItemSelected = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { triggerFilter() }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        val commonTextWatcher = object : TextWatcher {
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) { triggerFilter() }
            override fun afterTextChanged(s: Editable?) {}
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
        }

        spinner1.onItemSelectedListener = commonItemSelected
        spinner2.onItemSelectedListener = commonItemSelected
        spinner3.onItemSelectedListener = commonItemSelected
        et1.addTextChangedListener(commonTextWatcher)
        et2.addTextChangedListener(commonTextWatcher)
        et3.addTextChangedListener(commonTextWatcher)
    }

    private fun triggerFilter() {
        filteredList.clear()
        val q1 = et1.text.toString().trim().lowercase()
        val c1 = spinner1.selectedItem?.toString() ?: "All Columns"
        val q2 = et2.text.toString().trim().lowercase()
        val c2 = spinner2.selectedItem?.toString() ?: "All Columns"
        val use2 = row2.visibility == View.VISIBLE && q2.isNotEmpty()
        val q3 = et3.text.toString().trim().lowercase()
        val c3 = spinner3.selectedItem?.toString() ?: "All Columns"
        val use3 = row3.visibility == View.VISIBLE && q3.isNotEmpty()

        for (m in fullMotorList) {
            val match1 = checkMatch(m, q1, c1)
            val match2 = if (use2) checkMatch(m, q2, c2) else true
            val match3 = if (use3) checkMatch(m, q3, c3) else true
            if (match1 && match2 && match3) filteredList.add(m)
        }
        motorAdapter.notifyDataSetChanged()
        tvResultCount.text = "Found ${filteredList.size} Motors"
    }

    private fun checkMatch(m: Motor, query: String, category: String): Boolean {
        if (query.isEmpty()) return true
        return when (category) {
            "All Columns" -> m.sn.lowercase().contains(query) || m.tagNo.lowercase().contains(query) || m.description.lowercase().contains(query) || m.kw.lowercase().contains(query) || m.make.lowercase().contains(query) || m.section.lowercase().contains(query) || m.subSection.lowercase().contains(query) || m.startingMode.lowercase().contains(query) || m.cableSpec.lowercase().contains(query) || m.startingPoint.lowercase().contains(query) || m.mounting.lowercase().contains(query) || m.speedRpm.lowercase().contains(query) || m.frame.lowercase().contains(query) || m.bearingDE.lowercase().contains(query) || m.bearingNDE.lowercase().contains(query) || m.voltage.lowercase().contains(query) || m.current.lowercase().contains(query)
            "S.N." -> m.sn.lowercase().contains(query)
            "Tag No" -> m.tagNo.lowercase().contains(query)
            "Description" -> m.description.lowercase().contains(query)
            "KW" -> m.kw.lowercase().contains(query)
            "Make" -> m.make.lowercase().contains(query)
            "Section" -> m.section.lowercase().contains(query)
            "Sub-section" -> m.subSection.lowercase().contains(query)
            "Mode" -> m.startingMode.lowercase().contains(query)
            "Cable Spec" -> m.cableSpec.lowercase().contains(query)
            "Point" -> m.startingPoint.lowercase().contains(query)
            "Mounting" -> m.mounting.lowercase().contains(query)
            "Speed" -> m.speedRpm.lowercase().contains(query)
            "Frame" -> m.frame.lowercase().contains(query)
            "Bearing DE" -> m.bearingDE.lowercase().contains(query)
            "Bearing NDE" -> m.bearingNDE.lowercase().contains(query)
            "Voltage" -> m.voltage.lowercase().contains(query)
            "Current" -> m.current.lowercase().contains(query)
            else -> false
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        if (isAdmin) {
            menu.add(0, 1, 0, "Email Data to Admin")
            menu.add(0, 4, 0, "Admin Documents")
        }
        menu.add(0, 2, 0, "Logout")
        menu.add(0, 3, 0, "Quit App")
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            1 -> exportAndEmailRestricted()
            2 -> {
                val intent = Intent(this, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
            3 -> finishAffinity()
            4 -> showAdminPdfList()
        }
        return true
    }

    private fun showAdminPdfList() {
        try {
            val allAssets = assets.list("") ?: emptyArray()
            val encFiles = allAssets.filter { it.endsWith(".enc", ignoreCase = true) }.toTypedArray()

            if (encFiles.isEmpty()) {
                Toast.makeText(this, "No Encrypted Documents found (.enc) in assets.", Toast.LENGTH_LONG).show()
                return
            }
            AlertDialog.Builder(this)
                .setTitle("Secure Admin Documents")
                .setItems(encFiles) { _, which ->
                    decryptAndOpenPdf(encFiles[which])
                }
                .setNegativeButton("Close", null)
                .show()
        } catch (e: Exception) {
            Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun decryptAndOpenPdf(encFileName: String) {
        try {
            // SECURITY: Use the key passed from Login, or fail
            val password = secureKey ?: throw Exception("Authentication Key Missing")

            val keyBytes = MessageDigest.getInstance("SHA-256").digest(password.toByteArray(Charsets.UTF_8))
            val secretKey = SecretKeySpec(keyBytes, "AES")

            val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey)

            val encData = assets.open(encFileName).use { it.readBytes() }
            val pdfData = cipher.doFinal(encData)

            val pdfName = encFileName.removeSuffix(".enc") + ".pdf"
            val tempFile = File(cacheDir, pdfName)
            FileOutputStream(tempFile).use { it.write(pdfData) }

            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", tempFile)
            val intent = Intent(Intent.ACTION_VIEW)
            intent.setDataAndType(uri, "application/pdf")
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(intent, "Open Secure Doc..."))

        } catch (e: Exception) {
            Toast.makeText(this, "Decryption Failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun exportAndEmailRestricted() {
        if (!isAdmin) return
        try {
            val cacheFile = File(cacheDir, "motor_data_export.csv")
            cacheFile.bufferedWriter().use { writer ->
                writer.write("S.N.,Section,Sub-section,Descriptions,Tag No,KW,Mode,Cable,Point,Mounting,Speed,Frame,DE,NDE,Voltage,Current,Make\n")
                fullMotorList.forEach { m ->
                    writer.write("${m.sn},${m.section},${m.subSection},${m.description},${m.tagNo},${m.kw},${m.startingMode},${m.cableSpec},${m.startingPoint},${m.mounting},${m.speedRpm},${m.frame},${m.bearingDE},${m.bearingNDE},${m.voltage},${m.current},${m.make}\n")
                }
            }
            val contentUri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", cacheFile)
            val selectorIntent = Intent(Intent.ACTION_SENDTO).apply { data = Uri.parse("mailto:") }
            val emailIntent = Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_EMAIL, arrayOf("anshushukla2002@gmail.com"))
                putExtra(Intent.EXTRA_SUBJECT, "Motor List Data Export")
                putExtra(Intent.EXTRA_STREAM, contentUri)
                selector = selectorIntent
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(emailIntent, "Send Email..."))
        } catch (e: Exception) {
            Toast.makeText(this, "Export Error: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun showMotorDetailsDialog(motor: Motor) {
        val scrollView = ScrollView(this)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(60, 40, 60, 40) }
        val detailsMap = linkedMapOf(
            "S.N." to motor.sn, "Description" to motor.description, "Tag No" to motor.tagNo,
            "KW" to motor.kw, "Section" to motor.section, "Sub-Section" to motor.subSection,
            "Mode" to motor.startingMode, "Cable" to motor.cableSpec, "Point" to motor.startingPoint,
            "Mounting" to motor.mounting, "Speed" to motor.speedRpm, "Frame" to motor.frame,
            "DE Bearing" to motor.bearingDE, "NDE Bearing" to motor.bearingNDE,
            "Voltage" to motor.voltage, "Current" to motor.current, "Make" to motor.make
        )
        detailsMap.forEach { (label, value) ->
            layout.addView(TextView(this).apply {
                text = "$label: $value"; textSize = 16f; setPadding(0, 10, 0, 10); setTextColor(Color.BLACK)
            })
        }
        scrollView.addView(layout)
        val builder = AlertDialog.Builder(this)
            .setTitle("Motor Specifications")
            .setView(scrollView)
            .setNegativeButton("Close", null)
        if (isAdmin) {
            builder.setPositiveButton("Edit") { _, _ -> showMotorForm(motor, motor.sn) }
        }
        builder.show()
    }

    private fun showMotorForm(existingMotor: Motor?, snValue: String) {
        val scrollView = ScrollView(this)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(50, 20, 50, 20) }
        val fields = mutableMapOf<String, EditText>()
        val cols = listOf("S.N.", "Section", "Sub-section", "Descriptions", "Tag No", "KW", "Mode", "Cable", "Point", "Mounting", "Speed", "Frame", "DE", "NDE", "Voltage", "Current", "Make")
        cols.forEach { col ->
            val et = EditText(this).apply {
                hint = col
                if (col == "S.N.") setText(snValue)
                else if (existingMotor != null) {
                    setText(when(col) {
                        "Section" -> existingMotor.section; "Sub-section" -> existingMotor.subSection
                        "Descriptions" -> existingMotor.description; "Tag No" -> existingMotor.tagNo
                        "KW" -> existingMotor.kw; "Mode" -> existingMotor.startingMode
                        "Make" -> existingMotor.make; "Voltage" -> existingMotor.voltage
                        "Current" -> existingMotor.current; "Speed" -> existingMotor.speedRpm
                        "Frame" -> existingMotor.frame; "DE" -> existingMotor.bearingDE
                        "NDE" -> existingMotor.bearingNDE; "Cable" -> existingMotor.cableSpec
                        "Point" -> existingMotor.startingPoint; "Mounting" -> existingMotor.mounting
                        else -> ""
                    })
                }
            }
            layout.addView(et); fields[col] = et
        }
        scrollView.addView(layout)
        AlertDialog.Builder(this).setTitle(if (existingMotor == null) "Add New Motor" else "Edit Motor")
            .setView(scrollView)
            .setPositiveButton("Save") { _, _ ->
                val m = Motor(
                    id = existingMotor?.id ?: (fullMotorList.size + 1),
                    sn = fields["S.N."]?.text.toString(),
                    section = fields["Section"]?.text.toString(),
                    subSection = fields["Sub-section"]?.text.toString(),
                    description = fields["Descriptions"]?.text.toString(),
                    tagNo = fields["Tag No"]?.text.toString(),
                    kw = fields["KW"]?.text.toString(),
                    startingMode = fields["Mode"]?.text.toString(),
                    cableSpec = fields["Cable"]?.text.toString(),
                    startingPoint = fields["Point"]?.text.toString(),
                    mounting = fields["Mounting"]?.text.toString(),
                    speedRpm = fields["Speed"]?.text.toString(),
                    frame = fields["Frame"]?.text.toString(),
                    bearingDE = fields["DE"]?.text.toString(),
                    bearingNDE = fields["NDE"]?.text.toString(),
                    voltage = fields["Voltage"]?.text.toString(),
                    current = fields["Current"]?.text.toString(),
                    make = fields["Make"]?.text.toString()
                )
                if (existingMotor == null) fullMotorList.add(m) else fullMotorList[fullMotorList.indexOf(existingMotor)] = m
                rewriteEntireDataFile()
                triggerFilter()
            }.show()
    }

    private fun loadData() {
        val file = File(filesDir, FILE_NAME)
        if (file.exists() && file.length() > 10) {
            openFileInput(FILE_NAME).bufferedReader().use {
                val loaded = Gson().fromJson(it.readText(), Array<Motor>::class.java)
                fullMotorList.addAll(loaded)
            }
        } else { loadFromAssetsCSV() }
        triggerFilter()
    }

    private fun loadFromAssetsCSV() {
        try {
            val csvPattern = Pattern.compile(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)")
            assets.open("motor.csv").bufferedReader().useLines { lines ->
                lines.drop(1).forEachIndexed { idx, line ->
                    val rawTokens = csvPattern.split(line, -1)
                    val t = rawTokens.map { token ->
                        var cleaned = token.trim()
                        if (cleaned.startsWith("\"") && cleaned.endsWith("\"")) {
                            cleaned = cleaned.substring(1, cleaned.length - 1).replace("\"\"", "\"")
                        }
                        cleaned
                    }
                    if (t.size >= 17) {
                        fullMotorList.add(Motor(
                            id = idx + 1,
                            sn = t[0], section = t[1], subSection = t[2], description = t[3],
                            tagNo = t[4], kw = t[5], startingMode = t[6], cableSpec = t[7],
                            startingPoint = t[8], mounting = t[9], speedRpm = t[10], frame = t[11],
                            bearingDE = t[12], bearingNDE = t[13], voltage = t[14], current = t[15],
                            make = t[16]
                        ))
                    }
                }
            }
            rewriteEntireDataFile()
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun rewriteEntireDataFile() {
        openFileOutput(FILE_NAME, Context.MODE_PRIVATE).use { it.write(Gson().toJson(fullMotorList).toByteArray()) }
    }
}