package com.alecdorrington.hecate
package laminar
package i18n

import com.alecdorrington.megalingual.{Language, Plural}

/** The sign-in screen's words in Finnish. */
object Finnish extends SignInWording:

  override val signInNote: String = "Jatka kirjautumalla sisään."

  override val createAccountNote: String = "Aloita luomalla tili."

  override val useRecoveryCodeNote: String =
    "Valitse uusi salasana jonkin varakoodisi avulla."

  override val forgotPasswordNote: String =
    "Anna tilisi sähköpostiosoite, niin lähetämme sinulle linkin, jolla voit valita uuden salasanan."

  override val choosePasswordNote: String =
    "Joku muu asetti salasanasi. Kirjaudu sisään valitsemalla oma salasana, joka eroaa siitä."

  override val invitedNote: String =
    "Sinut on kutsuttu. Kirjaudu sisään tai jatka vieraana ilman tiliä."

  override val guestNote: String =
    "Jatka ilman tiliä. Se, joka kutsui sinut, näkee antamasi nimen."

  override val chooseNewPasswordNote: String =
    "Valitse tilillesi uusi salasana."

  override val confirmingEmailNote: String =
    "Vahvistetaan sähköpostiosoitettasi…"

  override val confirmAddressNote: String =
    "Vahvista tämä sähköpostiosoite vain, jos olet itse pyytänyt, että sitä käytetään tilisi osoitteena."

  override val usernameLabel: String = "Käyttäjätunnus"

  override val recoveryCodeLabel: String = "Varakoodi"

  override val passwordLabel: String = "Salasana"

  override val newPasswordLabel: String = "Uusi salasana"

  override val emailLabel: String = "Sähköpostiosoite"

  override val yourNameLabel: String = "Nimesi"

  override val capsLockOn: String = "Caps Lock on päällä."

  override val workingButton: String = "Käsitellään…"

  override val signInButton: String = "Kirjaudu sisään"

  override val createAccountButton: String = "Luo tili"

  override val resetPasswordButton: String = "Nollaa salasana"

  override val choosePasswordButton: String = "Valitse ja kirjaudu sisään"

  override val needAccountButton: String = "Tarvitsen tilin"

  override val forgotPasswordButton: String = "Unohditko salasanan?"

  override val backToSignInButton: String = "Takaisin kirjautumiseen"

  override val sendResetLinkButton: String = "Lähetä linkki"

  override val useRecoveryCodeButton: String = "Käytä sen sijaan varakoodia"

  override val useEmailButton: String = "Käytä sen sijaan sähköpostiosoitetta"

  override val continueButton: String = "Jatka"

  override val continueAsGuestButton: String = "Jatka vieraana"

  override val confirmAddressButton: String = "Vahvista sähköpostiosoite"

  override def atLeastCharacters(count: Int): String =
    Language.Finnish.plural(count) match
      case Plural.One => s"Vähintään $count merkki."
      case _          => s"Vähintään $count merkkiä."
