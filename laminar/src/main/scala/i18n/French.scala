package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in French. */
object French extends SignInWording:

  override val signInNote: String = "Connectez-vous pour continuer."

  override val createAccountNote: String = "Créez un compte pour commencer."

  override val useRecoveryCodeNote: String =
    "Utilisez l'un de vos codes de récupération pour choisir un nouveau mot de passe."

  override val forgotPasswordNote: String =
    "Saisissez l'adresse e-mail de votre compte, et nous vous enverrons un lien pour choisir un nouveau mot de passe."

  override val choosePasswordNote: String =
    "Quelqu'un d'autre a défini votre mot de passe. Choisissez-en un à vous, différent de celui-ci, pour vous connecter."

  override val invitedNote: String =
    "Vous avez reçu une invitation. Connectez-vous, ou continuez en tant qu'invité sans compte."

  override val guestNote: String =
    "Continuez sans compte. La personne à l'origine de l'invitation verra le nom que vous saisissez."

  override val chooseNewPasswordNote: String =
    "Choisissez un nouveau mot de passe pour votre compte."

  override val confirmingEmailNote: String =
    "Confirmation de votre adresse e-mail…"

  override val confirmAddressNote: String =
    "Ne confirmez cette adresse e-mail que si vous avez demandé à l'utiliser pour votre compte."

  override val usernameLabel: String = "Nom d'utilisateur"

  override val recoveryCodeLabel: String = "Code de récupération"

  override val passwordLabel: String = "Mot de passe"

  override val newPasswordLabel: String = "Nouveau mot de passe"

  override val emailLabel: String = "Adresse e-mail"

  override val yourNameLabel: String = "Votre nom"

  override val capsLockOn: String = "Le verrouillage des majuscules est activé."

  override val workingButton: String = "Veuillez patienter…"

  override val signInButton: String = "Se connecter"

  override val createAccountButton: String = "Créer un compte"

  override val resetPasswordButton: String = "Réinitialiser le mot de passe"

  override val choosePasswordButton: String = "Choisir et se connecter"

  override val needAccountButton: String = "Je n'ai pas de compte"

  override val forgotPasswordButton: String = "Mot de passe oublié ?"

  override val backToSignInButton: String = "Retour à la connexion"

  override val sendResetLinkButton: String = "Envoyer le lien"

  override val useRecoveryCodeButton: String =
    "Utiliser plutôt un code de récupération"

  override val useEmailButton: String = "Utiliser plutôt votre adresse e-mail"

  override val continueButton: String = "Continuer"

  override val continueAsGuestButton: String = "Continuer en tant qu'invité"

  override val confirmAddressButton: String = "Confirmer l'adresse e-mail"

  override def atLeastCharacters(count: Int): String =
    s"Au moins $count caractères."
