package com.github.wanoo21.snipscojetbrains

import com.intellij.credentialStore.CredentialAttributes
import com.intellij.credentialStore.Credentials
import com.intellij.credentialStore.generateServiceName
import com.intellij.ide.passwordSafe.PasswordSafe
import com.intellij.openapi.components.Service

private const val AUTH_KEY = "AUTH_KEY"
private const val SERVICE_NAME = "SnipsCo"
private const val TOKEN_USER = "token"

/**
 * [See documentation on persisting sensitive data](https://plugins.jetbrains.com/docs/intellij/persisting-sensitive-data.html)
 */
@Service(Service.Level.APP)
class CredentialsManager {

    fun getToken(): String {
        return getTokenOrNull() ?: throw IllegalStateException(MyBundle.message("settings.token.missing"))
    }

    fun getTokenOrNull(): String? {
        return PasswordSafe.instance.get(credentialAttributes())?.getPasswordAsString()
            ?.takeIf { it.isNotBlank() }
    }

    fun setToken(token: String) {
        val credentials = token.takeIf { it.isNotBlank() }?.let { Credentials(TOKEN_USER, it) }
        PasswordSafe.instance.set(credentialAttributes(), credentials)
    }

    private fun credentialAttributes(): CredentialAttributes {
        return CredentialAttributes(generateServiceName(SERVICE_NAME, AUTH_KEY))
    }
}
