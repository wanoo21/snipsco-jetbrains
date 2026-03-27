package com.github.wanoo21.snipscojetbrains

import com.intellij.openapi.components.service
import com.intellij.openapi.options.SearchableConfigurable
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBPasswordField
import com.intellij.util.ui.FormBuilder
import javax.swing.JComponent
import javax.swing.JPanel

class SnipsCoSettingsConfigurable : SearchableConfigurable {
    private var settingsComponent: SnipsCoSettingsComponent? = null
    private var storedToken: String = ""

    override fun getId(): String = "com.github.wanoo21.snipscojetbrains.settings"

    override fun getDisplayName(): String = MyBundle.message("settings.display.name")

    override fun createComponent(): JComponent {
        val component = SnipsCoSettingsComponent()
        settingsComponent = component
        return component.panel
    }

    override fun getPreferredFocusedComponent(): JComponent? = settingsComponent?.preferredFocusedComponent

    override fun isModified(): Boolean = settingsComponent?.token != storedToken

    override fun apply() {
        val token = settingsComponent?.token.orEmpty().trim()
        service<CredentialsManager>().setToken(token)
        storedToken = token
    }

    override fun reset() {
        storedToken = service<CredentialsManager>().getTokenOrNull().orEmpty()
        settingsComponent?.token = storedToken
    }

    override fun disposeUIResources() {
        settingsComponent = null
    }
}

private class SnipsCoSettingsComponent {
    private val tokenField = JBPasswordField()

    val panel: JPanel = FormBuilder.createFormBuilder()
        .addLabeledComponent(JBLabel(MyBundle.message("settings.token.label")), tokenField, 1, false)
        .addComponentFillVertically(JPanel(), 0)
        .panel

    val preferredFocusedComponent: JComponent = tokenField

    var token: String
        get() = String(tokenField.password)
        set(value) {
            tokenField.text = value
        }
}
