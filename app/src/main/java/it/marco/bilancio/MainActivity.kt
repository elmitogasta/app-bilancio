package it.marco.bilancio

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import it.marco.bilancio.data.Db
import it.marco.bilancio.export.PdfExporter
import it.marco.bilancio.export.XlsxExporter
import it.marco.bilancio.logic.Prefill
import it.marco.bilancio.logic.VoiceParser
import it.marco.bilancio.ui.AppBackground
import it.marco.bilancio.ui.AppModel
import it.marco.bilancio.ui.ArchiveDetailScreen
import it.marco.bilancio.ui.ArchiveScreen
import it.marco.bilancio.ui.BilancioTheme
import it.marco.bilancio.ui.BudgetScreen
import it.marco.bilancio.ui.CategoriesScreen
import it.marco.bilancio.ui.CategoryDetailScreen
import it.marco.bilancio.ui.DailyScreen
import it.marco.bilancio.ui.ExpenseEditScreen
import it.marco.bilancio.ui.HomeScreen
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        val model = AppModel(Db(applicationContext))
        setContent {
            BilancioTheme { App(model) }
        }
    }
}

sealed interface Screen {
    data object Home : Screen
    data class EditExpense(
        val expenseId: Long? = null,
        val prefill: Prefill? = null,
        val presetCategory: Long? = null
    ) : Screen
    data class CategoryDetail(val categoryId: Long, val budgetId: Long) : Screen
    data object BudgetEdit : Screen
    data object Categories : Screen
    data object Archive : Screen
    data class ArchiveDetail(val budgetId: Long) : Screen
    data class Daily(val budgetId: Long, val focus: LocalDate? = null) : Screen
}

@Composable
fun App(model: AppModel) {
    val context = LocalContext.current
    val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
    var exportBudgetId by remember { mutableStateOf<Long?>(null) }

    fun push(s: Screen) {
        stack.add(s)
    }

    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val text = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (res.resultCode == Activity.RESULT_OK && !text.isNullOrBlank()) {
            val prefill = VoiceParser.parse(text, model.db.categories(), LocalDate.now())
            push(Screen.EditExpense(prefill = prefill))
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val id = exportBudgetId
        if (uri != null && id != null) exportBudget(context, model, id, uri, pdf = true)
    }

    val xlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        val id = exportBudgetId
        if (uri != null && id != null) exportBudget(context, model, id, uri, pdf = false)
    }

    fun startVoice() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Es. \"45 euro carburante\"")
        }
        try {
            voiceLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "Riconoscimento vocale non disponibile su questo telefono", Toast.LENGTH_LONG).show()
        }
    }

    fun fileName(budgetId: Long, ext: String): String {
        val b = model.db.budget(budgetId)
        return if (b != null) "Bilancio_${b.start}_${b.end}.$ext" else "Bilancio.$ext"
    }

    BackHandler(enabled = stack.size > 1) { pop() }

    val current = stack.size to stack.last()
    Box(Modifier.fillMaxSize().background(AppBackground)) {
    AnimatedContent(
        targetState = current,
        transitionSpec = {
            if (targetState.first >= initialState.first) {
                (slideInHorizontally(tween(280)) { w -> w / 3 } + fadeIn(tween(280))) togetherWith
                    fadeOut(tween(180))
            } else {
                fadeIn(tween(280)) togetherWith
                    (slideOutHorizontally(tween(280)) { w -> w / 3 } + fadeOut(tween(220)))
            }
        },
        label = "screens"
    ) { (_, screen) ->
        when (screen) {
            Screen.Home -> HomeScreen(
                model = model,
                onAdd = { push(Screen.EditExpense()) },
                onVoice = { startVoice() },
                onCategory = { catId, budgetId -> push(Screen.CategoryDetail(catId, budgetId)) },
                onBudget = { push(Screen.BudgetEdit) },
                onCategories = { push(Screen.Categories) },
                onArchive = { push(Screen.Archive) },
                onDaily = { budgetId, focus -> push(Screen.Daily(budgetId, focus)) }
            )

            is Screen.EditExpense -> ExpenseEditScreen(
                model = model,
                expenseId = screen.expenseId,
                prefill = screen.prefill,
                presetCategory = screen.presetCategory,
                onClose = { pop() }
            )

            is Screen.CategoryDetail -> CategoryDetailScreen(
                model = model,
                categoryId = screen.categoryId,
                budgetId = screen.budgetId,
                onBack = { pop() },
                onEdit = { id -> push(Screen.EditExpense(expenseId = id)) },
                onAdd = { catId -> push(Screen.EditExpense(presetCategory = catId)) }
            )

            Screen.BudgetEdit -> BudgetScreen(model = model, onClose = { pop() })

            Screen.Categories -> CategoriesScreen(model = model, onBack = { pop() })

            Screen.Archive -> ArchiveScreen(
                model = model,
                onBack = { pop() },
                onOpen = { id -> push(Screen.ArchiveDetail(id)) }
            )

            is Screen.ArchiveDetail -> ArchiveDetailScreen(
                model = model,
                budgetId = screen.budgetId,
                onBack = { pop() },
                onCategory = { catId, budgetId -> push(Screen.CategoryDetail(catId, budgetId)) },
                onExportPdf = { id ->
                    exportBudgetId = id
                    pdfLauncher.launch(fileName(id, "pdf"))
                },
                onExportXlsx = { id ->
                    exportBudgetId = id
                    xlsxLauncher.launch(fileName(id, "xlsx"))
                },
                onDaily = { id -> push(Screen.Daily(id)) }
            )

            is Screen.Daily -> DailyScreen(
                model = model,
                budgetId = screen.budgetId,
                focusDate = screen.focus,
                onBack = { pop() },
                onEdit = { id -> push(Screen.EditExpense(expenseId = id)) }
            )
        }
    }
    }
}

private fun exportBudget(context: Context, model: AppModel, budgetId: Long, uri: Uri, pdf: Boolean) {
    val budget = model.db.budget(budgetId) ?: return
    val categories = model.db.categories()
    val expenses = model.db.expensesBetween(budget.start, budget.end)
    try {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            if (pdf) PdfExporter.write(out, budget, categories, expenses)
            else XlsxExporter.write(out, budget, categories, expenses)
        }
        Toast.makeText(context, "File salvato", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(context, "Errore nel salvataggio: ${e.message}", Toast.LENGTH_LONG).show()
    }
}
