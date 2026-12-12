package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Catalan. */
object Catalan extends SignInWording:

  override val signInNote: String = "Inicieu la sessió per continuar."

  override val createAccountNote: String = "Creeu un compte per començar."

  override val useRecoveryCodeNote: String =
    "Utilitzeu un dels vostres codis de recuperació per triar una contrasenya nova."

  override val forgotPasswordNote: String =
    "Escriviu l'adreça electrònica del vostre compte i us enviarem un enllaç per triar una contrasenya nova."

  override val choosePasswordNote: String =
    "Una altra persona ha establert la vostra contrasenya. Per iniciar la sessió, trieu-ne una de vostra, diferent d'aquesta."

  override val invitedNote: String =
    "Heu rebut una invitació. Inicieu la sessió, o continueu com a convidat sense compte."

  override val guestNote: String =
    "Continueu sense compte. Qui us ha convidat veurà el nom que introduïu."

  override val chooseNewPasswordNote: String =
    "Trieu una contrasenya nova per al vostre compte."

  override val confirmingEmailNote: String =
    "S'està confirmant la vostra adreça electrònica…"

  override val confirmAddressNote: String =
    "Confirmeu aquesta adreça electrònica només si heu demanat utilitzar-la per al vostre compte."

  override val usernameLabel: String = "Nom d'usuari"

  override val recoveryCodeLabel: String = "Codi de recuperació"

  override val passwordLabel: String = "Contrasenya"

  override val newPasswordLabel: String = "Contrasenya nova"

  override val emailLabel: String = "Adreça electrònica"

  override val yourNameLabel: String = "El vostre nom"

  override val capsLockOn: String = "Les majúscules estan activades."

  override val workingButton: String = "S'està processant…"

  override val signInButton: String = "Inicia la sessió"

  override val createAccountButton: String = "Crea un compte"

  override val resetPasswordButton: String = "Restableix la contrasenya"

  override val choosePasswordButton: String = "Tria i inicia la sessió"

  override val needAccountButton: String = "Necessito un compte"

  override val forgotPasswordButton: String = "Heu oblidat la contrasenya?"

  override val backToSignInButton: String = "Torna a l'inici de sessió"

  override val sendResetLinkButton: String = "Envia l'enllaç"

  override val useRecoveryCodeButton: String =
    "Utilitza un codi de recuperació en lloc d'això"

  override val useEmailButton: String =
    "Utilitza l'adreça electrònica en lloc d'això"

  override val continueButton: String = "Continua"

  override val continueAsGuestButton: String = "Continua com a convidat"

  override val confirmAddressButton: String = "Confirma l'adreça electrònica"

  override def atLeastCharacters(count: Int): String =
    s"Almenys $count caràcters."
