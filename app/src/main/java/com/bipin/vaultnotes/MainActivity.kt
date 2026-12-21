package com.bipin.vaultnotes

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private val notesList = mutableListOf<NoteModel>()
    private lateinit var notesContainer: LinearLayout
    private lateinit var searchInput: EditText
    private lateinit var emptyStateText: TextView
    private var currentFilter = "ALL"

    data class NoteModel(
        val id: Long,
        var title: String,
        var content: String,
        var category: String,
        var isPinned: Boolean,
        var timestamp: Long
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        prefs = getSharedPreferences("VaultNotesPrefs", Context.MODE_PRIVATE)

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#000000"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Header Layout
        val headerLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(48, 64, 48, 32)
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val logoView = TextView(this).apply {
            text = "⚡"
            textSize = 28f
            setPadding(0, 0, 16, 0)
        }

        val titleView = TextView(this).apply {
            text = "VaultNotes"
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#00FF66"))
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
        }

        val addBtn = Button(this).apply {
            text = "+ NEW"
            setTextColor(Color.parseColor("#000000"))
            typeface = Typeface.DEFAULT_BOLD
            setBackgroundDrawable(createRoundedDrawable(Color.parseColor("#00FF66"), 24f))
            setPadding(32, 0, 32, 0)
            setOnClickListener { showNoteEditor(null) }
        }

        headerLayout.addView(logoView)
        headerLayout.addView(titleView)
        headerLayout.addView(addBtn)
        rootLayout.addView(headerLayout)

        // Search Bar
        val searchContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(48, 16, 48, 16)
        }

        searchInput = EditText(this).apply {
            hint = "Search secure notes..."
            setHintTextColor(Color.parseColor("#555555"))
            setTextColor(Color.parseColor("#FFFFFF"))
            textSize = 16f
            setPadding(36, 28, 36, 28)
            background = createBorderDrawable(Color.parseColor("#1C1C1E"), Color.parseColor("#333333"), 24f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    filterAndRenderNotes(s.toString())
                }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
        }
        searchContainer.addView(searchInput)
        rootLayout.addView(searchContainer)

        // Category Filter Chips
        val chipsScroll = HorizontalScrollView(this).apply {
            isScrollbarFadingEnabled = true
            setPadding(48, 16, 48, 16)
        }
        
        val chipsLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val categories = listOf("ALL", "GENERAL", "WORK", "SECURE", "IDEAS")
        for (cat in categories) {
            val chip = TextView(this).apply {
                text = cat
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(32, 16, 32, 16)
                gravity = Gravity.CENTER
                val bg = if (cat == "ALL") createRoundedDrawable(Color.parseColor("#00FF66"), 18f)
                         else createBorderDrawable(Color.parseColor("#111111"), Color.parseColor("#2C2C2E"), 18f)
                background = bg
                setTextColor(if (cat == "ALL") Color.parseColor("#000000") else Color.parseColor("#AAAAAA"))
                setOnClickListener {
                    currentFilter = cat
                    updateChipStyles(chipsLayout, cat)
                    filterAndRenderNotes(searchInput.text.toString())
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, 0, 16, 0)
                }
            }
            chipsLayout.addView(chip)
        }
        chipsScroll.addView(chipsLayout)
        rootLayout.addView(chipsScroll)

        // Notes Scroll View Container
        val notesScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            setPadding(48, 16, 48, 16)
            isFillViewport = true
        }

        val notesWrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        emptyStateText = TextView(this).apply {
            text = "No vault entries found.\nTap '+ NEW' to create one."
            setTextColor(Color.parseColor("#444444"))
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 120, 0, 0)
            visibility = View.GONE
        }

        notesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        notesWrapper.addView(emptyStateText)
        notesWrapper.addView(notesContainer)
        notesScroll.addView(notesWrapper)
        rootLayout.addView(notesScroll)

        // Footer
        val footerLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 32)
            gravity = Gravity.CENTER
        }

        val footerText = TextView(this).apply {
            text = "Crafted by Bipin Kumar"
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#00FF66"))
            alpha = 0.8f
        }
        
        // Neon pulse animation for footer
        val colorAnim = ValueAnimator.ofObject(ArgbEvaluator(), Color.parseColor("#00FF66"), Color.parseColor("#008833")).apply {
            duration = 2000
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { animator ->
                footerText.setTextColor(animator.animatedValue as Int)
            }
            start()
        }

        footerLayout.addView(footerText)
        rootLayout.addView(footerLayout)

        setContentView(rootLayout)

        loadNotesFromPrefs()
        filterAndRenderNotes("")
    }

    private fun updateChipStyles(container: LinearLayout, selectedCat: String) {
        for (i in 0 until container.childCount) {
            val child = container.getChildAt(i) as TextView
            if (child.text.toString() == selectedCat) {
                child.background = createRoundedDrawable(Color.parseColor("#00FF66"), 18f)
                child.setTextColor(Color.parseColor("#000000"))
            } else {
                child.background = createBorderDrawable(Color.parseColor("#111111"), Color.parseColor("#2C2C2E"), 18f)
                child.setTextColor(Color.parseColor("#AAAAAA"))
            }
        }
    }

    private fun filterAndRenderNotes(query: String) {
        notesContainer.removeAllViews()

        val filtered = notesList.filter { note ->
            val matchesCat = currentFilter == "ALL" || note.category.equals(currentFilter, ignoreCase = true)
            val matchesQuery = note.title.contains(query, ignoreCase = true) || note.content.contains(query, ignoreCase = true)
            matchesCat && matchesQuery
        }.sortedWith(compareByDescending<NoteModel> { it.isPinned }.thenByDescending { it.timestamp })

        if (filtered.isEmpty()) {
            emptyStateText.visibility = View.VISIBLE
        } else {
            emptyStateText.visibility = View.GONE
            for (note in filtered) {
                notesContainer.addView(createNoteCard(note))
            }
        }
    }

    private fun createNoteCard(note: NoteModel): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = createBorderDrawable(Color.parseColor("#111111"), Color.parseColor("#222222"), 24f)
            setPadding(36, 32, 36, 32)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 0, 0, 24)
            }
            isClickable = true
            setOnClickListener { showNoteEditor(note) }
        }

        // Top Row: Category & Pin/Delete
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val catBadge = TextView(this).apply {
            text = note.category.uppercase()
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#00FF66"))
            background = createBorderDrawable(Color.parseColor("#0A2613"), Color.parseColor("#00FF66"), 12f)
            setPadding(16, 6, 16, 6)
        }

        val spacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, 0, 1f)
        }

        val pinBtn = TextView(this).apply {
            text = if (note.isPinned) "★" else "☆"
            textSize = 18f
            setTextColor(if (note.isPinned) Color.parseColor("#00FF66") else Color.parseColor("#666666"))
            setPadding(16, 0, 16, 0)
            setOnClickListener {
                note.isPinned = !note.isPinned
                saveNotesToPrefs()
                filterAndRenderNotes(searchInput.text.toString())
            }
        }

        val deleteBtn = TextView(this).apply {
            text = "✕"
            textSize = 16f
            setTextColor(Color.parseColor("#FF4444"))
            setPadding(16, 0, 0, 0)
            setOnClickListener {
                showDeleteConfirmation(note)
            }
        }

        topRow.addView(catBadge)
        topRow.addView(spacer)
        topRow.addView(pinBtn)
        topRow.addView(deleteBtn)
        card.addView(topRow)

        // Title
        val titleText = TextView(this).apply {
            text = note.title
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FFFFFF"))
            setPadding(0, 20, 0, 8)
        }
        card.addView(titleText)

        // Content Preview
        val contentText = TextView(this).apply {
            text = note.content
            textSize = 14f
            setTextColor(Color.parseColor("#AAAAAA"))
            maxLines = 3
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(0, 0, 0, 12)
        }
        card.addView(contentText)

        return card
    }

    private fun showNoteEditor(existingNote: NoteModel?) {
        val dialogLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#111111"))
            setPadding(48, 48, 48, 48)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val dialogTitle = TextView(this).apply {
            text = if (existingNote == null) "New Vault Entry" else "Edit Vault Entry"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#00FF66"))
            setPadding(0, 0, 0, 24)
        }
        dialogLayout.addView(dialogTitle)

        val titleInput = EditText(this).apply {
            hint = "Title"
            setHintTextColor(Color.parseColor("#555555"))
            setTextColor(Color.parseColor("#FFFFFF"))
            textSize = 16f
            setPadding(32, 24, 32, 24)
            background = createBorderDrawable(Color.parseColor("#1C1C1E"), Color.parseColor("#333333"), 16f)
            setText(existingNote?.title ?: "")
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 24) }
        }
        dialogLayout.addView(titleInput)

        val contentInput = EditText(this).apply {
            hint = "Secure note details..."
            setHintTextColor(Color.parseColor("#555555"))
            setTextColor(Color.parseColor("#FFFFFF"))
            textSize = 16f
            gravity = Gravity.TOP
            setPadding(32, 24, 32, 24)
            background = createBorderDrawable(Color.parseColor("#1C1C1E"), Color.parseColor("#333333"), 16f)
            setText(existingNote?.content ?: "")
            minHeight = 300
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 24) }
        }
        dialogLayout.addView(contentInput)

        // Category Selector Spinner / Horizontal layout
        val catLabel = TextView(this).apply {
            text = "SELECT CATEGORY"
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#888888"))
            setPadding(0, 0, 0, 8)
        }
        dialogLayout.addView(catLabel)

        val categories = arrayOf("GENERAL", "WORK", "SECURE", "IDEAS")
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, categories)
            background = createBorderDrawable(Color.parseColor("#1C1C1E"), Color.parseColor("#333333"), 16f)
            setPadding(16, 16, 16, 16)
            existingNote?.let { note ->
                val index = categories.indexOf(note.category.uppercase())
                if (index >= 0) setSelection(index)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 36) }
        }
        dialogLayout.addView(spinner)

        // Action Buttons
        val btnLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }

        val cancelBtn = Button(this).apply {
            text = "CANCEL"
            setTextColor(Color.parseColor("#AAAAAA"))
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(24, 0, 24, 0)
        }

        val saveBtn = Button(this).apply {
            text = "SAVE"
            setTextColor(Color.parseColor("#000000"))
            typeface = Typeface.DEFAULT_BOLD
            setBackgroundDrawable(createRoundedDrawable(Color.parseColor("#00FF66"), 16f))
            setPadding(48, 0, 48, 0)
        }

        btnLayout.addView(cancelBtn)
        btnLayout.addView(saveBtn)
        dialogLayout.addView(btnLayout)

        val dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar)
            .setView(dialogLayout)
            .create()

        cancelBtn.setOnClickListener { dialog.dismiss() }

        saveBtn.setOnClickListener {
            val titleText = titleInput.text.toString().trim()
            val contentText = contentInput.text.toString().trim()
            val selectedCat = spinner.selectedItem.toString()

            if (titleText.isEmpty() && contentText.isEmpty()) {
                Toast.makeText(this, "Cannot save empty note", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (existingNote == null) {
                val newNote = NoteModel(
                    id = System.currentTimeMillis(),
                    title = if (titleText.isEmpty()) "Untitled Note" else titleText,
                    content = contentText,
                    category = selectedCat,
                    isPinned = false,
                    timestamp = System.currentTimeMillis()
                )
                notesList.add(newNote)
            } else {
                existingNote.title = if (titleText.isEmpty()) "Untitled Note" else titleText
                existingNote.content = contentText
                existingNote.category = selectedCat
                existingNote.timestamp = System.currentTimeMillis()
            }

            saveNotesToPrefs()
            filterAndRenderNotes(searchInput.text.toString())
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun showDeleteConfirmation(note: NoteModel) {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar)
            .setTitle("Delete Entry")
            .setMessage("Are you sure you want to delete this vault note?")
            .setPositiveButton("DELETE") { _, _ ->
                notesList.remove(note)
                saveNotesToPrefs()
                filterAndRenderNotes(searchInput.text.toString())
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }

    private fun saveNotesToPrefs() {
        val jsonArray = JSONArray()
        for (note in notesList) {
            val obj = JSONObject().apply {
                put("id", note.id)
                put("title", note.title)
                put("content", note.content)
                put("category", note.category)
                put("isPinned", note.isPinned)
                put("timestamp", note.timestamp)
            }
            jsonArray.put(obj)
        }
        prefs.edit().putString("NOTES_DATA", jsonArray.toString()).apply()
    }

    private fun loadNotesFromPrefs() {
        notesList.clear()
        val jsonString = prefs.getString("NOTES_DATA", null) ?: return
        try {
            val jsonArray = JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                notesList.add(
                    NoteModel(
                        id = obj.getLong("id"),
                        title = obj.getString("title"),
                        content = obj.getString("content"),
                        category = obj.optString("category", "GENERAL"),
                        isPinned = obj.optBoolean("isPinned", false),
                        timestamp = obj.getLong("timestamp")
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun createRoundedDrawable(color: Int, radiusDp: Float): GradientDrawable {
        val density = resources.displayMetrics.density
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusDp * density
            setColor(color)
        }
    }

    private fun createBorderDrawable(bgColor: Int, borderColor: Int, radiusDp: Float): GradientDrawable {
        val density = resources.displayMetrics.density
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusDp * density
            setColor(bgColor)
            setStroke((1.5 * density).toInt(), borderColor)
        }
    }
}