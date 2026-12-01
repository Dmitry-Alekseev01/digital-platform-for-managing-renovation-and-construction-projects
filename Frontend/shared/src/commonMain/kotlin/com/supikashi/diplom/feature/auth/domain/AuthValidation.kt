package com.supikashi.diplom.feature.auth.domain

private val emailPattern = Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")

internal fun isValidAuthEmail(email: String): Boolean = emailPattern.matches(email)

internal fun isValidNewPassword(password: String): Boolean = password.characterCount() in 8..128

internal fun invalidLoginFields(email: String, password: String): Set<AuthField> = buildSet {
    if (!isValidAuthEmail(email)) add(AuthField.Email)
    if (password.isEmpty()) add(AuthField.Password)
}

internal fun invalidRegistrationFields(displayName: String, email: String, password: String): Set<AuthField> = buildSet {
    addAll(invalidLoginFields(email, password))
    if (displayName.isBlank() || displayName.characterCount() > 120) add(AuthField.DisplayName)
    if (!isValidNewPassword(password)) add(AuthField.Password)
}

private fun String.characterCount(): Int = length - (1 until length).count { index ->
    this[index - 1].isHighSurrogate() && this[index].isLowSurrogate()
}
