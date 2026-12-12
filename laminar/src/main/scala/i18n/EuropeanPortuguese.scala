package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in European Portuguese. */
object EuropeanPortuguese extends SignInWording:

  override val signInNote: String = "Inicie sessão para continuar."

  override val createAccountNote: String = "Crie uma conta para começar."

  override val useRecoveryCodeNote: String =
    "Use um dos seus códigos de recuperação para escolher uma nova palavra-passe."

  override val forgotPasswordNote: String =
    "Introduza o endereço de e-mail da sua conta, e enviar-lhe-emos uma ligação para escolher uma nova palavra-passe."

  override val choosePasswordNote: String =
    "Outra pessoa definiu a sua palavra-passe. Para iniciar sessão, escolha uma sua, diferente dessa."

  override val invitedNote: String =
    "Recebeu um convite. Inicie sessão, ou continue como convidado, sem conta."

  override val guestNote: String =
    "Continue sem conta. Quem lhe enviou o convite verá o nome que indicar."

  override val chooseNewPasswordNote: String =
    "Escolha uma nova palavra-passe para a sua conta."

  override val confirmingEmailNote: String =
    "A confirmar o seu endereço de e-mail…"

  override val confirmAddressNote: String =
    "Confirme este endereço de e-mail apenas se pediu para o usar na sua conta."

  override val usernameLabel: String = "Nome de utilizador"

  override val recoveryCodeLabel: String = "Código de recuperação"

  override val passwordLabel: String = "Palavra-passe"

  override val newPasswordLabel: String = "Nova palavra-passe"

  override val emailLabel: String = "Endereço de e-mail"

  override val yourNameLabel: String = "O seu nome"

  override val capsLockOn: String = "O Caps Lock está ativado."

  override val workingButton: String = "Aguarde…"

  override val signInButton: String = "Iniciar sessão"

  override val createAccountButton: String = "Criar conta"

  override val resetPasswordButton: String = "Repor a palavra-passe"

  override val choosePasswordButton: String = "Escolher e iniciar sessão"

  override val needAccountButton: String = "Preciso de uma conta"

  override val forgotPasswordButton: String = "Esqueceu-se da palavra-passe?"

  override val backToSignInButton: String = "Voltar ao início de sessão"

  override val sendResetLinkButton: String = "Enviar ligação"

  override val useRecoveryCodeButton: String =
    "Usar antes um código de recuperação"

  override val useEmailButton: String = "Usar antes o endereço de e-mail"

  override val continueButton: String = "Continuar"

  override val continueAsGuestButton: String = "Continuar como convidado"

  override val confirmAddressButton: String = "Confirmar o endereço de e-mail"

  override def atLeastCharacters(count: Int): String =
    s"Pelo menos $count carateres."
