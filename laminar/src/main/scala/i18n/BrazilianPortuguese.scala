package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Brazilian Portuguese. */
object BrazilianPortuguese extends SignInWording:

  override val signInNote: String = "Entre para continuar."

  override val createAccountNote: String = "Crie uma conta para começar."

  override val useRecoveryCodeNote: String =
    "Use um dos seus códigos de recuperação para escolher uma nova senha."

  override val forgotPasswordNote: String =
    "Digite o e-mail da sua conta, e enviaremos um link para você escolher uma nova senha."

  override val choosePasswordNote: String =
    "Outra pessoa definiu sua senha. Para entrar, escolha uma senha própria, diferente dela."

  override val invitedNote: String =
    "Você recebeu um convite. Entre, ou continue como convidado, sem conta."

  override val guestNote: String =
    "Continue sem conta. Quem convidou você verá o nome que você informar."

  override val chooseNewPasswordNote: String =
    "Escolha uma nova senha para sua conta."

  override val confirmingEmailNote: String = "Confirmando seu e-mail…"

  override val confirmAddressNote: String =
    "Confirme este endereço de e-mail somente se você pediu para usá-lo em sua conta."

  override val usernameLabel: String = "Nome de usuário"

  override val recoveryCodeLabel: String = "Código de recuperação"

  override val passwordLabel: String = "Senha"

  override val newPasswordLabel: String = "Nova senha"

  override val emailLabel: String = "E-mail"

  override val yourNameLabel: String = "Seu nome"

  override val capsLockOn: String = "O Caps Lock está ativado."

  override val workingButton: String = "Aguarde…"

  override val signInButton: String = "Entrar"

  override val createAccountButton: String = "Criar conta"

  override val resetPasswordButton: String = "Redefinir a senha"

  override val choosePasswordButton: String = "Escolher e entrar"

  override val needAccountButton: String = "Preciso de uma conta"

  override val forgotPasswordButton: String = "Esqueceu a senha?"

  override val backToSignInButton: String = "Voltar para a tela de entrada"

  override val sendResetLinkButton: String = "Enviar link"

  override val useRecoveryCodeButton: String =
    "Usar um código de recuperação em vez disso"

  override val useEmailButton: String = "Usar o e-mail em vez disso"

  override val continueButton: String = "Continuar"

  override val continueAsGuestButton: String = "Continuar como convidado"

  override val confirmAddressButton: String = "Confirmar e-mail"

  override def atLeastCharacters(count: Int): String =
    s"Pelo menos $count caracteres."
