package com.alecdorrington.hecate
package laminar
package i18n

/**
  * The sign-in screen's words in Spanish, as Spain and Latin America both have
  * them, but where they differ.
  */
trait Spanish extends SignInWording:

  override val signInNote: String = "Inicie sesión para continuar."

  override val createAccountNote: String = "Cree una cuenta para empezar."

  override val useRecoveryCodeNote: String =
    "Use uno de sus códigos de recuperación para elegir una contraseña nueva."

  override val forgotPasswordNote: String =
    "Escriba el correo electrónico de su cuenta y le enviaremos un enlace para elegir una contraseña nueva."

  override val choosePasswordNote: String =
    "Otra persona ha establecido su contraseña. Elija una propia, distinta de esa, para iniciar sesión."

  override val invitedNote: String =
    "Tiene una invitación. Inicie sesión, o continúe como invitado sin cuenta."

  override val guestNote: String =
    "Continúe sin cuenta. Quien haya enviado la invitación verá el nombre que escriba."

  override val chooseNewPasswordNote: String =
    "Elija una contraseña nueva para su cuenta."

  override val confirmingEmailNote: String =
    "Confirmando su correo electrónico…"

  override val confirmAddressNote: String =
    "Confirme esta dirección de correo electrónico solo si ha solicitado usarla para su cuenta."

  override val usernameLabel: String = "Nombre de usuario"

  override val recoveryCodeLabel: String = "Código de recuperación"

  override val passwordLabel: String = "Contraseña"

  override val newPasswordLabel: String = "Contraseña nueva"

  override val emailLabel: String = "Correo electrónico"

  override val yourNameLabel: String = "Su nombre"

  override val capsLockOn: String = "Las mayúsculas están activadas."

  override val workingButton: String = "Un momento…"

  override val signInButton: String = "Iniciar sesión"

  override val createAccountButton: String = "Crear cuenta"

  override val resetPasswordButton: String = "Restablecer la contraseña"

  override val choosePasswordButton: String = "Elegir e iniciar sesión"

  override val needAccountButton: String = "Necesito una cuenta"

  override val forgotPasswordButton: String = "¿Ha olvidado la contraseña?"

  override val backToSignInButton: String = "Volver al inicio de sesión"

  override val sendResetLinkButton: String = "Enviar el enlace"

  override val useRecoveryCodeButton: String =
    "Usar un código de recuperación en su lugar"

  override val useEmailButton: String = "Usar el correo electrónico en su lugar"

  override val continueButton: String = "Continuar"

  override val continueAsGuestButton: String = "Continuar como invitado"

  override val confirmAddressButton: String = "Confirmar el correo electrónico"

  override def atLeastCharacters(count: Int): String =
    s"Al menos $count caracteres."

/** The sign-in screen's words in European Spanish. */
object EuropeanSpanish extends Spanish
