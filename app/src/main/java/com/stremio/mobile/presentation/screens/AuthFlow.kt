package com.stremio.mobile.presentation.screens

import com.stremio.mobile.core.tr
import com.stremio.mobile.presentation.components.tvInitialFocus
import com.stremio.mobile.presentation.components.tvTextFieldKeys
import androidx.activity.compose.BackHandler
import com.stremio.mobile.presentation.components.LocalIsTv
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import com.stremio.mobile.server.ServerSelection
import com.stremio.mobile.server.StreamingServerState
import com.stremio.mobile.server.formatServerErrorMessage
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalAutofillManager
import com.stremio.mobile.core.theme.AccentPurple
import com.stremio.mobile.core.theme.DarkMutedText
import com.stremio.mobile.core.theme.DarkBackground
import com.stremio.mobile.presentation.components.StremioMark
import com.stremio.mobile.presentation.components.ThemedButton
import com.stremio.mobile.presentation.components.ThemedTextButton
import com.stremio.mobile.presentation.components.StremioName

private enum class AuthScreen { Intro, Server, Login, Signup, AskReset, Reset }

class AuthActions(
    val onUseServer: (String) -> Unit,
    val onAddServer: (String) -> Boolean,
    val onRemoveServer: (String) -> Unit,
    val onLogin: (email: String, password: String) -> Unit,
    val onSignup: (email: String, password: String) -> Unit,
    val onAskReset: (email: String, onAsked: (code: String?, file: String) -> Unit) -> Unit,
    val onReset: (email: String, code: String, newPassword: String, onDone: () -> Unit) -> Unit,
    val onClearError: () -> Unit,
)

/** The accounts are of the server in use, so the first thing to choose is the server. */
@Composable
fun AuthFlow(
    server: StreamingServerState,
    serverSelection: ServerSelection,
    hasAccounts: Boolean?,
    isLoading: Boolean,
    error: String?,
    actions: AuthActions,
) {
    var screen by rememberSaveable { mutableStateOf(AuthScreen.Intro) }
    var email by rememberSaveable { mutableStateOf("") }
    var resetCode by rememberSaveable { mutableStateOf<String?>(null) }
    var resetFile by rememberSaveable { mutableStateOf("") }

    fun open(next: AuthScreen) {
        actions.onClearError()
        screen = next
    }

    BackHandler(enabled = screen != AuthScreen.Intro) {
        open(if (screen == AuthScreen.AskReset || screen == AuthScreen.Reset) AuthScreen.Login else AuthScreen.Intro)
    }

    when (screen) {
        AuthScreen.Intro -> IntroScreen(
            server = server,
            serverSelection = serverSelection,
            hasAccounts = hasAccounts,
            isLoading = isLoading,
            error = error,
            onServer = { open(AuthScreen.Server) },
            onLogin = { open(AuthScreen.Login) },
            onSignup = { open(AuthScreen.Signup) },
        )

        AuthScreen.Server -> AuthFormScaffold(
            title = tr("Server"),
            subtitle = tr("This device has a server of its own. With a central server at home, the account, the library ") +
                tr("and the films are the same on every screen."),
            isLoading = false,
            error = (server as? StreamingServerState.Failed)?.let { formatServerErrorMessage(it.message) },
            onBack = { open(AuthScreen.Intro) },
        ) {
            ServerSelectionCard(
                selection = serverSelection,
                onUse = actions.onUseServer,
                onAdd = actions.onAddServer,
                onRemove = actions.onRemoveServer,
            )
            AuthButton(text = tr("Continue"), onClick = { open(AuthScreen.Intro) })
        }

        AuthScreen.Login -> LoginScreen(
            serverName = serverName(serverSelection),
            email = email,
            onEmailChange = { email = it },
            isLoading = isLoading,
            error = error,
            onBack = { open(AuthScreen.Intro) },
            onSubmit = actions.onLogin,
            onSignup = { open(AuthScreen.Signup) },
            onForgot = { open(AuthScreen.AskReset) },
        )

        AuthScreen.Signup -> SignupScreen(
            serverName = serverName(serverSelection),
            isLoading = isLoading,
            error = error,
            onBack = { open(AuthScreen.Intro) },
            onSubmit = actions.onSignup,
            onLogin = { open(AuthScreen.Login) },
        )

        AuthScreen.AskReset -> AuthFormScaffold(
            title = tr("New password"),
            subtitle = tr("The server writes a code that only who has access to it can read. It is good for one hour."),
            isLoading = isLoading,
            error = error,
            onBack = { open(AuthScreen.Login) },
        ) {
            val ask = {
                actions.onClearError()
                actions.onAskReset(email) { code, file ->
                    resetCode = code
                    resetFile = file
                    screen = AuthScreen.Reset
                }
            }
            val isReady = !isLoading && email.isNotBlank()
            AuthTextField(
                value = email,
                onValueChange = { email = it },
                label = tr("Email"),
                onDone = { if (isReady) ask() },
            )
            AuthButton(text = tr("Get the code"), enabled = isReady, onClick = ask)
        }

        AuthScreen.Reset -> ResetScreen(
            code = resetCode,
            file = resetFile,
            isLoading = isLoading,
            error = error,
            onBack = { open(AuthScreen.Login) },
            onSubmit = { code, password -> actions.onReset(email, code, password) { screen = AuthScreen.Login } },
        )
    }
}

private fun serverName(selection: ServerSelection): String =
    if (selection.isLocal) tr("this device") else selection.selected.substringAfter("://").substringBefore(':')

@Composable
private fun IntroScreen(
    server: StreamingServerState,
    serverSelection: ServerSelection,
    hasAccounts: Boolean?,
    isLoading: Boolean,
    error: String?,
    onServer: () -> Unit,
    onLogin: () -> Unit,
    onSignup: () -> Unit,
) {
    val isTv = LocalIsTv.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFC2521A),
                        0.18f to Color(0xFF5A2A1C),
                        0.42f to DarkBackground,
                        1.0f to DarkBackground,
                    ),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 31.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(if (isTv) 12.dp else 18.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                StremioMark(modifier = Modifier.size(if (isTv) 44.dp else 58.dp))
                StremioName(fontSize = if (isTv) 26.sp else 32.sp, color = Color.White)
            }
            if (!isTv) Spacer(modifier = Modifier.height(30.dp))
            Text(
                text = tr("Your films, on every screen"),
                color = Color.White,
                fontSize = if (isTv) 24.sp else 35.sp,
                lineHeight = if (isTv) 30.sp else 40.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = tr("What your home keeps and your add-ons bring, in one place"),
                color = DarkMutedText,
                fontSize = if (isTv) 15.sp else 18.sp,
                lineHeight = 24.sp,
            )
            if (!isTv) Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x1FFFFFFF))
                    .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Server: %s", serverName(serverSelection)),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = when (server) {
                            is StreamingServerState.Ready -> if (server.baseUrl.startsWith("https://")) tr("Connected, with its certificate") else tr("Ready")
                            is StreamingServerState.Failed -> formatServerErrorMessage(server.message)
                            else -> tr("Connecting…")
                        },
                        color = if (server is StreamingServerState.Failed) Color(0xFFFFC66D) else DarkMutedText,
                        fontSize = 13.sp,
                    )
                }
                ThemedTextButton(text = tr("Change"), onClick = onServer)
            }
            val isReady = server is StreamingServerState.Ready && !isLoading
            // On a server where nobody has an account, making the first one comes first.
            if (hasAccounts == false) {
                AuthButton(text = tr("Create the first account"), enabled = isReady, isMain = true, onClick = onSignup)
                Text(
                    text = tr("The first account is the main one of this server. More can be added later."),
                    color = DarkMutedText,
                    fontSize = 14.sp,
                )
            } else {
                AuthButton(text = tr("Log in"), enabled = isReady, isMain = true, onClick = onLogin)
                AuthButton(
                    text = tr("Create an account"),
                    containerColor = Color(0x33FFFFFF),
                    enabled = isReady,
                    onClick = onSignup,
                )
            }
            if (error != null) {
                Text(text = tr(error), color = Color(0xFFFFC66D), fontSize = 14.sp, lineHeight = 19.sp)
            }
        }
    }
}

@Composable
private fun LoginScreen(
    serverName: String,
    email: String,
    onEmailChange: (String) -> Unit,
    isLoading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSubmit: (String, String) -> Unit,
    onSignup: () -> Unit,
    onForgot: () -> Unit,
) {
    var password by rememberSaveable { mutableStateOf("") }
    val autofillManager = LocalAutofillManager.current

    fun submit() {
        if (isLoading) return
        autofillManager?.commit()
        onSubmit(email, password)
    }

    AuthFormScaffold(
        title = tr("Log in"),
        subtitle = tr("With the account you have on %s.", serverName),
        isLoading = isLoading,
        error = error,
        onBack = onBack,
    ) {
        AuthTextField(
            value = email,
            onValueChange = onEmailChange,
            label = tr("Email"),
            modifier = Modifier.semantics { contentType = ContentType.EmailAddress }
        )
        AuthTextField(
            value = password,
            onValueChange = { password = it },
            label = tr("Password"),
            isPassword = true,
            modifier = Modifier.semantics { contentType = ContentType.Password },
            onDone = ::submit,
        )
        AuthButton(
            text = if (isLoading) tr("Logging in...") else tr("Log in"),
            enabled = !isLoading,
            onClick = ::submit,
        )
        TextLink(text = tr("Forgot the password?"), onClick = onForgot)
        TextLink(text = tr("Don't have an account? Create one"), onClick = onSignup)
    }
}

@Composable
private fun SignupScreen(
    serverName: String,
    isLoading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSubmit: (String, String) -> Unit,
    onLogin: () -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordConfirm by rememberSaveable { mutableStateOf("") }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    val autofillManager = LocalAutofillManager.current

    fun submit() {
        if (isLoading) return
        localError = if (password != passwordConfirm) tr("Passwords do not match") else null
        if (localError == null) {
            autofillManager?.commit()
            onSubmit(email, password)
        }
    }

    AuthFormScaffold(
        title = tr("Create an account"),
        subtitle = tr("It exists only on %s. The email is just the name to log in: nothing is sent to it.", serverName),
        isLoading = isLoading,
        error = localError ?: error,
        onBack = onBack,
    ) {
        AuthTextField(
            value = email,
            onValueChange = { email = it },
            label = tr("Email"),
            modifier = Modifier.semantics { contentType = ContentType.EmailAddress }
        )
        AuthTextField(
            value = password,
            onValueChange = { password = it },
            label = tr("Password"),
            isPassword = true,
            modifier = Modifier.semantics { contentType = ContentType.NewPassword }
        )
        AuthTextField(
            value = passwordConfirm,
            onValueChange = { passwordConfirm = it },
            label = tr("Confirm password"),
            isPassword = true,
            modifier = Modifier.semantics { contentType = ContentType.NewPassword },
            onDone = ::submit,
        )
        AuthButton(
            text = if (isLoading) tr("Creating account...") else tr("Create account"),
            enabled = !isLoading,
            onClick = ::submit,
        )
        TextLink(text = tr("Already have an account? Log in"), onClick = onLogin)
    }
}

@Composable
private fun ResetScreen(
    code: String?,
    file: String,
    isLoading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSubmit: (code: String, password: String) -> Unit,
) {
    var typedCode by rememberSaveable { mutableStateOf(code.orEmpty()) }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordConfirm by rememberSaveable { mutableStateOf("") }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }

    fun submit() {
        if (isLoading || typedCode.isBlank()) return
        localError = if (password != passwordConfirm) tr("Passwords do not match") else null
        if (localError == null) onSubmit(typedCode, password)
    }

    AuthFormScaffold(
        title = tr("New password"),
        subtitle = if (code != null) {
            tr("This device has the server, so the code is already here.")
        } else {
            tr("If there is an account with that email, the code is in this file of the server: %s", file)
        },
        isLoading = isLoading,
        error = localError ?: error,
        onBack = onBack,
    ) {
        AuthTextField(value = typedCode, onValueChange = { typedCode = it }, label = tr("Code"))
        AuthTextField(value = password, onValueChange = { password = it }, label = tr("New password"), isPassword = true)
        AuthTextField(
            value = passwordConfirm,
            onValueChange = { passwordConfirm = it },
            label = tr("Confirm password"),
            isPassword = true,
            onDone = ::submit,
        )
        AuthButton(
            text = tr("Change the password"),
            enabled = !isLoading && typedCode.isNotBlank(),
            onClick = ::submit,
        )
    }
}

@Composable
private fun AuthFormScaffold(
    title: String,
    subtitle: String,
    isLoading: Boolean,
    error: String?,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .wrapContentWidth()
            .widthIn(max = 720.dp)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 26.dp),
        contentPadding = PaddingValues(top = 30.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            // The remote control has a Back key.
            if (!LocalIsTv.current) {
                TextLink(text = tr("Back"), onClick = onBack)
                Spacer(modifier = Modifier.height(42.dp))
                StremioMark(modifier = Modifier.size(46.dp))
                Spacer(modifier = Modifier.height(34.dp))
            }
            Text(
                text = title,
                color = Color.White,
                fontSize = 34.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = subtitle,
                color = DarkMutedText,
                fontSize = 16.sp,
                lineHeight = 22.sp,
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Above the fields: under them it is hidden by the keyboard.
                if (error != null) {
                    Text(
                        text = tr(error),
                        color = Color(0xFFFFC66D),
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                    )
                }
                content()
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .size(28.dp),
                        color = AccentPurple,
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isPassword: Boolean = false,
    modifier: Modifier = Modifier,
    /** For the last field: what the keyboard does when it is accepted. The others go to the next one. */
    onDone: (() -> Unit)? = null,
) {
    var isShown by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.tvTextFieldKeys().fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (isPassword && !isShown) PasswordVisualTransformation() else VisualTransformation.None,
        // Without the type, the keyboard corrects the password and adds spaces, and nobody sees it.
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = if (isPassword) KeyboardType.Password else KeyboardType.Email,
            imeAction = if (onDone == null) ImeAction.Next else ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(
            onDone = {
                defaultKeyboardAction(ImeAction.Done)
                onDone?.invoke()
            },
        ),
        // On a television the arrows would stop on it.
        trailingIcon = if (isPassword && !LocalIsTv.current) {
            {
                // Not a stop for the "next" key of the keyboard, which goes to the next field.
                IconButton(onClick = { isShown = !isShown }, modifier = Modifier.focusProperties { canFocus = false }) {
                    Icon(
                        imageVector = if (isShown) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (isShown) tr("Hide password") else tr("Show password"),
                        tint = DarkMutedText,
                    )
                }
            }
        } else {
            null
        },
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = AccentPurple,
            unfocusedBorderColor = Color(0xFF5E5058),
            focusedLabelColor = DarkMutedText,
            unfocusedLabelColor = DarkMutedText,
            cursorColor = AccentPurple,
        ),
    )
}

@Composable
fun AuthButton(
    text: String,
    containerColor: Color = AccentPurple,
    enabled: Boolean = true,
    /** On a television the screen opens with the focus here. */
    isMain: Boolean = false,
    onClick: () -> Unit,
) {
    ThemedButton(
        text = text,
        onClick = onClick,
        enabled = enabled,
        modifier = (if (isMain) Modifier.tvInitialFocus(ready = enabled) else Modifier)
            .fillMaxWidth()
            .height(58.dp),
        containerColor = containerColor,
    )
}

@Composable
private fun TextLink(
    text: String,
    onClick: () -> Unit,
) {
    Text(
        text = text,
        modifier = Modifier
            .clickable(onClick = onClick)
            // Room for the ring that shows the focus.
            .padding(if (LocalIsTv.current) PaddingValues(horizontal = 14.dp, vertical = 6.dp) else PaddingValues()),
        color = Color.White,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
    )
}
