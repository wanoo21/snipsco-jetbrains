package com.github.wanoo21.snipscojetbrains

import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiUtilBase
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.JBUI
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.http.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.awt.BorderLayout
import java.awt.GridLayout
import javax.swing.JComponent
import javax.swing.JLabel
import javax.swing.JPanel

val LANGUAGE_MAP = mapOf(
    "html" to "markup",
    "xml" to "markup",
    "svg" to "markup",
    "css" to "css",
    "scss" to "scss",
    "less" to "less",
    "javascript" to "javascript",
    "javascriptreact" to "javascript",
    "typescript" to "typescript",
    "typescriptreact" to "typescript",
    "json" to "json",
    "jsonc" to "json",
    "yaml" to "yaml",
    "shellscript" to "bash",
    "bash" to "bash",
    "c" to "c",
    "cpp" to "cpp",
    "csharp" to "csharp",
    "java" to "java",
    "go" to "go",
    "rust" to "rust",
    "swift" to "swift",
    "kotlin" to "kotlin",
    "objective-c" to "objectivec",
    "python" to "python",
    "php" to "php",
    "ruby" to "ruby",
    "sql" to "sql",
    "graphql" to "graphql",
    "dockerfile" to "docker",
    "handlebars" to "handlebars",
    "markdown" to "markdown",
    )

class SnipsCoAction : AnAction() {
    override fun actionPerformed(event: AnActionEvent) {
        val editor = event.getData(CommonDataKeys.EDITOR) ?: return
        val file = event.getData(CommonDataKeys.VIRTUAL_FILE) ?: return
        val psiFile = event.getData(CommonDataKeys.PSI_FILE) ?: return
        val selectedText = editor.selectionModel.selectedText ?: return
        val lineRange = editor.selectionModel.run {
            "$selectionStart-$selectionEnd"
        }
        val detectedLanguage = detectSnippetLanguage(psiFile, editor.selectionModel.selectionStart, selectedText)
        val language = LANGUAGE_MAP[detectedLanguage] ?: "plaintext"
        val fileName = file.name
        SendSnippetDialog(event.project, selectedText, language, fileName, lineRange).show()
    }

    override fun update(event: AnActionEvent) {
        val editor = event.getData(CommonDataKeys.EDITOR)
        event.presentation.isEnabled = editor?.selectionModel?.hasSelection() == true
    }

    private fun postSelectedText(
        selectedText: String,
        comment: String,
        language: String,
        fileName: String,
        lineRange: String,
    ) {
        HttpClient(CIO).use { client ->
            runBlocking {
                client.post(SNIPSCO_API_URL) {
                    header("X-Token", service<CredentialsManager>().getToken())
                    contentType(ContentType.Application.Json)
                    setBody(
                        buildJsonObject {
                            put("code", selectedText)
                            put("notes", comment)
                            put("language", language)
                            put("filename", fileName)
                            put("lineRange", lineRange)
                        }.toString(),
                    )
                }
            }
        }
    }

    private fun notify(project: Project?, content: String, type: NotificationType) {
        NotificationGroupManager.getInstance()
            .getNotificationGroup("SnipsCo")
            .createNotification(content, type)
            .notify(project)
    }

    private fun detectSnippetLanguage(psiFile: PsiFile, selectionStart: Int, selectedText: String): String {
        val firstCodeChar = selectedText.indexOfFirst { !it.isWhitespace() }.takeIf { it >= 0 } ?: 0
        val offset = (selectionStart + firstCodeChar).coerceAtMost(psiFile.textLength.coerceAtLeast(1) - 1)
        val injectedLanguage = InjectedLanguageManager.getInstance(psiFile.project)
            .findInjectedElementAt(psiFile, offset)
            ?.containingFile
            ?.language

        return (injectedLanguage ?: PsiUtilBase.getLanguageAtOffset(psiFile, offset)).id.lowercase()
    }

    companion object {
        private const val SNIPSCO_API_URL = "https://snipsco.com/snipsco/gists/save"
    }

    private inner class SendSnippetDialog(
        private val project: Project?,
        private val selectedText: String,
        private val language: String,
        private val fileName: String,
        private val lineRange: String,
    ) : DialogWrapper(project, true) {
        private val commentField = JBTextField()
        private val panel = JPanel(BorderLayout(0, JBUI.scale(12))).apply {
            border = JBUI.Borders.empty(12)
            add(
                JPanel(GridLayout(2, 1, 0, JBUI.scale(6))).apply {
                    add(JLabel(MyBundle.message("dialog.comment.label")))
                    add(commentField)
                },
                BorderLayout.CENTER,
            )
        }

        init {
            title = MyBundle.message("dialog.title")
            setOKButtonText(MyBundle.message("dialog.send.button"))
            init()
        }

        override fun createCenterPanel(): JComponent = panel

        override fun getPreferredFocusedComponent(): JComponent = commentField

        override fun doOKAction() {
            val comment = commentField.text

            ApplicationManager.getApplication().executeOnPooledThread {
                try {
                    postSelectedText(selectedText, comment, language, fileName, lineRange)
                    ApplicationManager.getApplication().invokeLater(
                        {
                            close(OK_EXIT_CODE)
                            notify(project, MyBundle.message("notification.send.success"), NotificationType.INFORMATION)
                        },
                        ModalityState.any(),
                    )
                } catch (exception: Exception) {
                    ApplicationManager.getApplication().invokeLater(
                        { setErrorText(exception.message ?: MyBundle.message("notification.send.failure")) },
                        ModalityState.any(),
                    )
                }
            }
        }
    }
}
